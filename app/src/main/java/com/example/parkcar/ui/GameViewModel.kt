package com.example.parkcar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.parkcar.data.AcademyMethod
import com.example.parkcar.data.AcademyScenario
import com.example.parkcar.data.LevelRepository
import com.example.parkcar.data.LocalStorage
import com.example.parkcar.engine.ControlInput
import com.example.parkcar.engine.ParkingCoach
import com.example.parkcar.engine.SoundAndHaptics
import com.example.parkcar.engine.VehiclePhysics
import com.example.parkcar.model.CameraViewMode
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.CoachPlan
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.Gear
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.MirrorConfig
import com.example.parkcar.model.ParkingResult
import com.example.parkcar.model.SteeringSample
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.TimeOfDay
import com.example.parkcar.model.WeatherType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

enum class AppScreen {
    MENU,
    STAGES,
    ACADEMY,
    EDITOR,
    PLAY
}

data class GameUiState(
    val screen: AppScreen = AppScreen.MENU,
    val settings: GameSettings = GameSettings(),
    val levels: List<LevelDef> = LevelRepository.campaignLevels,
    val customMaps: List<LevelDef> = emptyList(),
    val levelStars: Map<String, Int> = emptyMap(),
    val academySeals: Set<String> = emptySet(),
    val activeLevel: LevelDef = LevelRepository.campaignLevels.first(),
    val activeAcademyMethod: AcademyMethod? = null,
    val timeOfDay: TimeOfDay = TimeOfDay.DAWN,
    val weather: WeatherType = WeatherType.CLEAR,
    val cameraMode: CameraViewMode = CameraViewMode.TOP_DOWN,
    val headYawDeg: Float = 0f,
    val carPose: CarPose = LevelRepository.campaignLevels.first().startPose,
    val telemetry: Telemetry = Telemetry(),
    val brakeLightOn: Boolean = false,
    val gearRejectFlash: Boolean = false,
    val animPhase: Float = 0f,
    // Coach & Path Planning
    val coachPlan: CoachPlan? = null,
    val coachAnalyzing: Boolean = false,
    val coachPanelOpen: Boolean = false,
    val coachDemoPlaying: Boolean = false,
    val coachDemoSpeed: Float = 1.0f,
    val coachDemoStepIdx: Int = 0,
    val coachGuidedStepIdx: Int = 0,
    val showSearchTree: Boolean = false,
    val coachAnswer: String = "",
    val coachCallout: String = "",
    // Mirrors & Overlays
    val mirrorPanelOpen: Boolean = false,
    val magnifiedMirror: Int? = null, // -1 left, 0 center, +1 right
    val settingsOpen: Boolean = false,
    val result: ParkingResult? = null,
    // Toast / quick feedback
    val statusBanner: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = LocalStorage(application)
    private val physics = VehiclePhysics()
    val audio = SoundAndHaptics(application)

    private val _ui = MutableStateFlow(GameUiState())
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    // Live touch input registers (avoiding recomposition lag)
    @Volatile private var inputThrottle = 0f
    @Volatile private var inputBrake = 0f
    @Volatile private var userSteeringActive = false
    @Volatile private var twoBtnFwd = false
    @Volatile private var twoBtnRev = false
    @Volatile private var twoBtnBrake = false
    @Volatile private var twoBtnHoldSec = 0f
    @Volatile private var lastTapFwd = true

    private var simJob: Job? = null
    private var steeringHistory = mutableListOf<SteeringSample>()
    private var historySampleTimer = 0f
    private var demoWaypointCursor = 0f
    private var rejectFlashTimer = 0f
    private var bannerTimer = 0f

    init {
        val loadedSettings = storage.loadSettings()
        audio.settings = loadedSettings
        audio.start()
        _ui.value = _ui.value.copy(
            settings = loadedSettings,
            customMaps = storage.loadCustomMaps(),
            levelStars = storage.loadStars(),
            academySeals = storage.loadAcademySeals()
        )
        startLoop()
    }

    override fun onCleared() {
        super.onCleared()
        simJob?.cancel()
        audio.stop()
    }

    private fun startLoop() {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.04f)
                lastNs = now

                val st = _ui.value
                audio.mutedForPause = st.screen != AppScreen.PLAY || st.settingsOpen || st.result != null

                if (st.screen == AppScreen.PLAY && st.result == null) {
                    val newPhase = st.animPhase + dt
                    if (rejectFlashTimer > 0f) rejectFlashTimer -= dt
                    if (bannerTimer > 0f) bannerTimer -= dt

                    if (st.coachDemoPlaying && st.coachPlan != null && st.coachPlan.steps.isNotEmpty()) {
                        stepDemo(st, dt, newPhase)
                    } else {
                        stepPhysics(st, dt, newPhase)
                    }
                }
                delay(16L)
            }
        }
    }

    private fun stepDemo(st: GameUiState, dt: Float, newPhase: Float) {
        val plan = st.coachPlan ?: return
        val stepIdx = st.coachDemoStepIdx.coerceIn(0, plan.steps.lastIndex)
        val step = plan.steps[stepIdx]
        val pts = step.waypoints
        if (pts.size < 2) {
            _ui.value = st.copy(coachDemoPlaying = false, animPhase = newPhase)
            return
        }
        demoWaypointCursor += dt * st.coachDemoSpeed * 3.8f
        if (demoWaypointCursor >= pts.lastIndex) {
            if (stepIdx < plan.steps.lastIndex) {
                demoWaypointCursor = 0f
                _ui.value = st.copy(coachDemoStepIdx = stepIdx + 1, animPhase = newPhase, coachCallout = plan.steps[stepIdx + 1].instruction)
                return
            } else {
                physics.setDemoState(pts.last(), 0f, Gear.P, 0f)
                _ui.value = st.copy(coachDemoPlaying = false, carPose = pts.last(), animPhase = newPhase, coachCallout = "Demo Complete! Your turn.")
                return
            }
        }
        val i0 = demoWaypointCursor.toInt().coerceIn(0, pts.lastIndex - 1)
        val frac = demoWaypointCursor - i0
        val p0 = pts[i0]; val p1 = pts[i0 + 1]
        val interp = CarPose(
            x = p0.x + (p1.x - p0.x) * frac,
            y = p0.y + (p1.y - p0.y) * frac,
            yaw = p0.yaw + com.example.parkcar.model.normalizeAngleRad(p1.yaw - p0.yaw) * frac
        )
        val speedDemo = if (step.gear == Gear.R) -1.1f * st.coachDemoSpeed else 1.4f * st.coachDemoSpeed
        physics.setDemoState(interp, step.targetSteeringDeg, step.gear, speedDemo)
        val sens = com.example.parkcar.engine.GeometryEngine.computeSensors(interp, st.settings.vehicleType, st.activeLevel.obstacles, speedDemo)
        audio.speedMs = speedDemo
        audio.sensorClosestCm = sens.closestCm
        audio.sensorFront = sens.closestIsFront
        audio.sensorSide = sens.closestSide
        _ui.value = st.copy(
            carPose = interp,
            telemetry = st.telemetry.copy(
                steeringWheelDeg = step.targetSteeringDeg,
                gear = step.gear,
                speedKmh = abs(speedDemo * 3.6f),
                sensors = sens
            ),
            coachCallout = step.instruction,
            animPhase = newPhase
        )
    }

    private fun stepPhysics(st: GameUiState, dt: Float, newPhase: Float) {
        if (twoBtnFwd || twoBtnRev) twoBtnHoldSec += dt else twoBtnHoldSec = 0f

        val tel = physics.step(
            dtRaw = dt,
            input = ControlInput(
                throttle = inputThrottle,
                brake = inputBrake,
                steeringWheelTargetDeg = physics.steeringWheelDeg,
                isUserSteering = userSteeringActive,
                twoBtnFwdHeld = twoBtnFwd,
                twoBtnRevHeld = twoBtnRev,
                twoBtnBrakeHeld = twoBtnBrake,
                twoBtnHoldDurationSec = twoBtnHoldSec,
                lastTapFwd = lastTapFwd
            ),
            level = st.activeLevel,
            settings = st.settings
        )

        if (physics.steeringHitLockEvent) audio.playSteeringLockBump()
        physics.lastCollisionEvent?.let { (spd, isCurb) ->
            if (isCurb) audio.playCurbRub() else audio.playImpact(spd)
        }

        // Sync audio engine live telemetry
        audio.speedMs = tel.speedMs
        audio.steeringRatio = tel.steeringWheelDeg / st.settings.vehicleType.maxSteeringWheelDeg
        audio.isReverse = tel.gear == Gear.R
        audio.sensorClosestCm = tel.sensors.closestCm
        audio.sensorFront = tel.sensors.closestIsFront
        audio.sensorSide = tel.sensors.closestSide
        audio.env = st.activeLevel.environment
        audio.weather = st.weather

        // Sample steering comparison graph
        historySampleTimer += dt
        val activeStep = st.coachPlan?.steps?.getOrNull(st.coachGuidedStepIdx)
        if (historySampleTimer >= 0.25f && abs(tel.speedMs) > 0.05f) {
            historySampleTimer = 0f
            steeringHistory.add(
                SteeringSample(
                    timeSec = tel.elapsedSec,
                    actualDeg = tel.steeringWheelDeg,
                    optimalDeg = activeStep?.targetSteeringDeg ?: 0f
                )
            )
            if (steeringHistory.size > 160) steeringHistory.removeAt(0)
        }

        // Advance guided coach step when driver reaches waypoint cleanly
        var guidedIdx = st.coachGuidedStepIdx
        var callout = st.coachCallout
        if (activeStep != null) {
            val dEnd = hypot(physics.pose.x - activeStep.endPose.x, physics.pose.y - activeStep.endPose.y)
            if (dEnd < 0.65f && guidedIdx < (st.coachPlan?.steps?.lastIndex ?: 0)) {
                guidedIdx++
                callout = st.coachPlan?.steps?.getOrNull(guidedIdx)?.instruction ?: ""
                audio.playGearClick()
            } else if (dEnd < 0.55f && guidedIdx == (st.coachPlan?.steps?.lastIndex ?: 0) && tel.insideBay) {
                callout = "Inside bay! Straighten & shift P"
            } else if (tel.sensors.closestCm <= 32f) {
                callout = "STOP — ${tel.sensors.closestHazardName} ${tel.sensors.closestCm.toInt()} cm!"
            } else {
                callout = activeStep.instruction
            }
        } else if (tel.sensors.closestCm <= 38f && st.settings.assistantLevel != com.example.parkcar.model.AssistantLevel.OFF) {
            callout = "CAUTION: ${tel.sensors.closestHazardName} ${tel.sensors.closestCm.toInt()} cm"
        } else if (tel.insideBay && abs(tel.alignmentErrorDeg) <= 5f) {
            callout = "Aligned inside bay — tap P to finish!"
        } else {
            callout = ""
        }

        _ui.value = st.copy(
            carPose = physics.pose,
            telemetry = tel,
            brakeLightOn = physics.brakeLightOn,
            gearRejectFlash = rejectFlashTimer > 0f,
            animPhase = newPhase,
            coachGuidedStepIdx = guidedIdx,
            coachCallout = callout,
            statusBanner = if (bannerTimer > 0f) st.statusBanner else null
        )
    }

    // --- Navigation ---
    fun navigateTo(screen: AppScreen) {
        _ui.value = _ui.value.copy(screen = screen, settingsOpen = false, coachPanelOpen = false, mirrorPanelOpen = false)
    }

    fun startLevel(level: LevelDef, academyMethod: AcademyMethod? = null, autoAnalyze: Boolean = false) {
        physics.reset(level.startPose, Gear.D)
        steeringHistory.clear()
        historySampleTimer = 0f
        demoWaypointCursor = 0f
        inputBrake = 0f; inputThrottle = 0f; twoBtnFwd = false; twoBtnRev = false; twoBtnBrake = false
        _ui.value = _ui.value.copy(
            screen = AppScreen.PLAY,
            activeLevel = level,
            activeAcademyMethod = academyMethod,
            timeOfDay = level.defaultTime,
            weather = level.defaultWeather,
            carPose = level.startPose,
            telemetry = Telemetry(gear = Gear.D),
            headYawDeg = 0f,
            result = null,
            coachPlan = null,
            coachDemoPlaying = false,
            coachGuidedStepIdx = 0,
            coachDemoStepIdx = 0,
            coachAnswer = "",
            statusBanner = level.teachingTip.takeIf { it.isNotBlank() }
        )
        bannerTimer = 4.0f
        if (autoAnalyze) analyzeWithCoach(openPanel = false, startDemo = true)
    }

    fun restartLevel() {
        startLevel(_ui.value.activeLevel, _ui.value.activeAcademyMethod)
    }

    fun nextLevel() {
        val all = _ui.value.levels
        val curIdx = all.indexOfFirst { it.id == _ui.value.activeLevel.id }
        val next = if (curIdx in 0 until all.lastIndex) all[curIdx + 1] else all.first()
        startLevel(next)
    }

    fun finishParkingCheck() {
        val st = _ui.value
        if (!st.telemetry.insideBay) {
            showBanner("Move inside the cyan parking bay before finishing!")
            audio.playShiftRejected()
            return
        }
        val res = physics.evaluateResult(st.activeLevel, st.telemetry, steeringHistory.toList())
        storage.saveStars(st.activeLevel.id, res.stars)
        st.activeAcademyMethod?.let { m ->
            if (res.stars >= 2) storage.saveAcademySeal(m.id)
        }
        audio.playVictory()
        _ui.value = st.copy(
            result = res,
            levelStars = storage.loadStars(),
            academySeals = storage.loadAcademySeals(),
            coachDemoPlaying = false
        )
    }

    // --- Controls ---
    fun onSteeringDelta(deltaDeg: Float) {
        val locked = physics.applyDirectSteeringDelta(deltaDeg, _ui.value.settings.vehicleType, _ui.value.settings.steeringDeadzoneDeg)
        if (locked) audio.playSteeringLockBump()
    }

    fun onSteeringAbsolute(deg: Float) {
        physics.setSteeringWheelAbsolute(deg, _ui.value.settings.vehicleType)
    }

    fun onSteeringDragActive(active: Boolean) {
        userSteeringActive = active
    }

    fun centerSteering() {
        physics.centerSteering()
        audio.playMirrorTick()
    }

    fun setThrottle(v: Float) { inputThrottle = v }
    fun setBrake(v: Float) { inputBrake = v }
    fun setTwoBtnFwd(down: Boolean) {
        twoBtnFwd = down
        if (down) lastTapFwd = true
    }
    fun setTwoBtnRev(down: Boolean) {
        twoBtnRev = down
        if (down) lastTapFwd = false
    }
    fun setTwoBtnBrake(down: Boolean) { twoBtnBrake = down }

    fun selectGear(target: Gear) {
        if (physics.tryShiftGear(target)) {
            audio.playGearClick()
            if (target == Gear.P && _ui.value.telemetry.insideBay && abs(physics.speedMs) < 0.2f) {
                finishParkingCheck()
            }
        } else {
            audio.playShiftRejected()
            rejectFlashTimer = 0.65f
            showBanner("Stop the car before switching between D and R!")
        }
    }

    // --- Views, Graphics, Environment ---
    fun cycleCameraMode() {
        val next = when (_ui.value.cameraMode) {
            CameraViewMode.TOP_DOWN -> CameraViewMode.COCKPIT
            CameraViewMode.COCKPIT -> CameraViewMode.SPLIT
            CameraViewMode.SPLIT -> CameraViewMode.TOP_DOWN
        }
        _ui.value = _ui.value.copy(cameraMode = next)
    }

    fun toggleGraphicsMode() {
        val cur = _ui.value.settings
        val next = cur.copy(graphicsMode = if (cur.graphicsMode == GraphicsMode.REALISTIC) GraphicsMode.SIMPLE else GraphicsMode.REALISTIC)
        updateSettings(next)
        showBanner("Graphics: ${next.graphicsMode.label} (identical physics!)")
    }

    fun cycleTimeOfDay() {
        val vals = TimeOfDay.entries
        val next = vals[(vals.indexOf(_ui.value.timeOfDay) + 1) % vals.size]
        _ui.value = _ui.value.copy(timeOfDay = next)
    }

    fun cycleWeather() {
        val vals = WeatherType.entries
        val next = vals[(vals.indexOf(_ui.value.weather) + 1) % vals.size]
        _ui.value = _ui.value.copy(weather = next)
    }

    fun adjustHeadYaw(deltaDeg: Float) {
        val next = (_ui.value.headYawDeg + deltaDeg).coerceIn(-180f, 180f)
        _ui.value = _ui.value.copy(headYawDeg = next)
    }

    fun setHeadYaw(deg: Float) {
        _ui.value = _ui.value.copy(headYawDeg = deg)
    }

    // --- Mirrors ---
    fun toggleMirrorPanel() {
        _ui.value = _ui.value.copy(mirrorPanelOpen = !_ui.value.mirrorPanelOpen, coachPanelOpen = false)
    }

    fun adjustMirror(side: Int, dYaw: Float, dPitch: Float) {
        val s = _ui.value.settings
        val updated = when (side) {
            -1 -> s.copy(leftMirror = s.leftMirror.copy(yawDeg = (s.leftMirror.yawDeg + dYaw).coerceIn(-30f, 25f), pitchDeg = (s.leftMirror.pitchDeg + dPitch).coerceIn(-22f, 18f)))
            1 -> s.copy(rightMirror = s.rightMirror.copy(yawDeg = (s.rightMirror.yawDeg + dYaw).coerceIn(-25f, 30f), pitchDeg = (s.rightMirror.pitchDeg + dPitch).coerceIn(-22f, 18f)))
            else -> s.copy(centerMirror = s.centerMirror.copy(yawDeg = (s.centerMirror.yawDeg + dYaw).coerceIn(-20f, 20f), pitchDeg = (s.centerMirror.pitchDeg + dPitch).coerceIn(-15f, 15f)))
        }
        updateSettings(updated)
    }

    fun setMirrorConfig(side: Int, cfg: MirrorConfig) {
        val s = _ui.value.settings
        val updated = when (side) {
            -1 -> s.copy(leftMirror = cfg)
            1 -> s.copy(rightMirror = cfg)
            else -> s.copy(centerMirror = cfg)
        }
        updateSettings(updated)
    }

    fun autoAlignMirrors() {
        val s = _ui.value.settings
        updateSettings(
            s.copy(
                leftMirror = MirrorConfig(yawDeg = -14f, pitchDeg = -2f, convex = true),
                rightMirror = MirrorConfig(yawDeg = 14f, pitchDeg = -4f, convex = true, autoTiltDeg = 9f),
                centerMirror = MirrorConfig(yawDeg = 0f, pitchDeg = 1f, convex = false)
            )
        )
        audio.playMirrorTick()
        showBanner("All 3 mirrors auto-aligned!")
    }

    fun curbDipRightMirror() {
        val s = _ui.value.settings
        updateSettings(s.copy(rightMirror = s.rightMirror.copy(pitchDeg = -14f, yawDeg = 8f)))
        audio.playMirrorTick()
        showBanner("Right mirror dipped to rear wheel & curb")
    }

    fun setMagnifiedMirror(side: Int?) {
        _ui.value = _ui.value.copy(magnifiedMirror = side)
    }

    // --- Coach AI ---
    fun toggleCoachPanel() {
        _ui.value = _ui.value.copy(coachPanelOpen = !_ui.value.coachPanelOpen, mirrorPanelOpen = false)
    }

    fun analyzeWithCoach(openPanel: Boolean = true, startDemo: Boolean = false) {
        val st = _ui.value
        _ui.value = st.copy(coachAnalyzing = true, coachPanelOpen = openPanel, coachDemoPlaying = false)
        viewModelScope.launch {
            val plan = withContext(Dispatchers.Default) {
                ParkingCoach.planFromPose(st.carPose, st.settings.vehicleType, st.activeLevel, preferSafeMargin = true)
            }
            demoWaypointCursor = 0f
            _ui.value = _ui.value.copy(
                coachPlan = plan,
                coachAnalyzing = false,
                coachGuidedStepIdx = 0,
                coachDemoStepIdx = 0,
                coachDemoPlaying = startDemo && plan.steps.isNotEmpty(),
                coachAnswer = plan.summary
            )
        }
    }

    fun toggleDemoPlayback() {
        val st = _ui.value
        if (st.coachPlan == null || st.coachPlan.steps.isEmpty()) {
            analyzeWithCoach(openPanel = true, startDemo = true)
            return
        }
        val play = !st.coachDemoPlaying
        if (play && st.coachDemoStepIdx >= st.coachPlan.steps.lastIndex && demoWaypointCursor > 0f) {
            demoWaypointCursor = 0f
            _ui.value = st.copy(coachDemoPlaying = true, coachDemoStepIdx = 0)
        } else {
            _ui.value = st.copy(coachDemoPlaying = play)
        }
    }

    fun setDemoSpeed(spd: Float) {
        _ui.value = _ui.value.copy(coachDemoSpeed = spd)
    }

    fun toggleSearchTree() {
        _ui.value = _ui.value.copy(showSearchTree = !_ui.value.showSearchTree)
    }

    fun askCoach(question: String) {
        val st = _ui.value
        val ans = ParkingCoach.answerQuestion(question, st.carPose, st.settings.vehicleType, st.activeLevel, st.telemetry, st.coachPlan)
        _ui.value = st.copy(coachAnswer = ans)
    }

    // --- Settings ---
    fun setSettingsOpen(open: Boolean) {
        _ui.value = _ui.value.copy(settingsOpen = open)
    }

    fun updateSettings(next: GameSettings) {
        audio.settings = next
        storage.saveSettings(next)
        _ui.value = _ui.value.copy(settings = next)
    }

    // --- Map Editor ---
    fun saveCustomMap(level: LevelDef) {
        val existing = storage.loadCustomMaps().filterNot { it.id == level.id }.toMutableList()
        existing.add(0, level.copy(isCustom = true))
        storage.saveCustomMaps(existing)
        _ui.value = _ui.value.copy(customMaps = existing)
        showBanner("Saved \"${level.title}\"")
    }

    fun deleteCustomMap(id: String) {
        val remaining = storage.loadCustomMaps().filterNot { it.id == id }
        storage.saveCustomMaps(remaining)
        _ui.value = _ui.value.copy(customMaps = remaining)
    }

    fun exportLevelJson(level: LevelDef): String = storage.exportLevelJson(level)

    fun importLevelJson(json: String): LevelDef? {
        val parsed = storage.importLevelJson(json) ?: return null
        saveCustomMap(parsed)
        return parsed
    }

    fun testSolvable(level: LevelDef, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val plan = withContext(Dispatchers.Default) {
                ParkingCoach.planFromPose(level.startPose, _ui.value.settings.vehicleType, level)
            }
            onResult(
                if (!plan.isEscapePlan && plan.steps.isNotEmpty())
                    "Solvable! ${plan.steps.size} steps, ${plan.totalShifts} shifts, clearance ${plan.minClearanceCm.toInt()} cm."
                else
                    "Warning: ${plan.summary}"
            )
        }
    }

    private fun showBanner(msg: String) {
        bannerTimer = 3.2f
        _ui.value = _ui.value.copy(statusBanner = msg)
    }
}
