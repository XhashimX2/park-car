package com.example.parkcar.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parkcar.model.AssistantLevel
import com.example.parkcar.model.CameraViewMode
import com.example.parkcar.model.DrivingControlMode
import com.example.parkcar.model.Gear
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.MirrorConfig
import com.example.parkcar.model.ParkingResult
import com.example.parkcar.model.SteeringInputMode
import com.example.parkcar.model.SteeringSample
import com.example.parkcar.ui.GameUiState
import com.example.parkcar.ui.GameViewModel
import com.example.parkcar.ui.controls.GearSelectorStrip
import com.example.parkcar.ui.controls.PedalsCluster
import com.example.parkcar.ui.controls.SteeringJoystickControl
import com.example.parkcar.ui.controls.SteeringWheelControl
import com.example.parkcar.ui.controls.TwoButtonDirectCluster
import com.example.parkcar.ui.render.CockpitViewCanvas
import com.example.parkcar.ui.render.MirrorGlassView
import com.example.parkcar.ui.render.TopDownRenderer.renderWorld
import com.example.ui.theme.AmberReverse
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldStar
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun GamePlayScreen(
    ui: GameUiState,
    vm: GameViewModel,
    onExitToMenu: () -> Unit
) {
    BackHandler {
        when {
            ui.settingsOpen -> vm.setSettingsOpen(false)
            ui.coachPanelOpen -> vm.toggleCoachPanel()
            ui.mirrorPanelOpen -> vm.toggleMirrorPanel()
            ui.magnifiedMirror != null -> vm.setMagnifiedMirror(null)
            else -> onExitToMenu()
        }
    }

    var userZoom by remember { mutableFloatStateOf(1.0f) }
    var camRotDeg by remember { mutableFloatStateOf(0f) }
    var smoothCamX by remember { mutableFloatStateOf(ui.carPose.x) }
    var smoothCamY by remember { mutableFloatStateOf(ui.carPose.y) }
    val textMeasurer = rememberTextMeasurer()

    // Gently damped camera chase targeting midpoint between car & bay
    val targetCamX = ui.carPose.x * 0.62f + ui.activeLevel.bay.centerX * 0.38f
    val targetCamY = ui.carPose.y * 0.62f + ui.activeLevel.bay.centerY * 0.38f
    smoothCamX += (targetCamX - smoothCamX) * 0.14f
    smoothCamY += (targetCamY - smoothCamY) * 0.14f

    val autoZoomBoost = if (ui.settings.autoZoomNearBay && ui.telemetry.sensors.closestCm < 120f) 1.15f else 1.0f
    val effectivePxPerM = (54f * userZoom * autoZoomBoost).coerceIn(24f, 130f)
    val activeStep = ui.coachPlan?.steps?.getOrNull(
        if (ui.coachDemoPlaying) ui.coachDemoStepIdx else ui.coachGuidedStepIdx
    )
    val coachTargetSteerDeg = if (ui.settings.assistantLevel == AssistantLevel.FULL) activeStep?.targetSteeringDeg else null
    val activeMirrorHighlight = if (ui.settings.assistantLevel != AssistantLevel.OFF) activeStep?.mirrorFocus else null

    val isRightAutoTilted = ui.settings.autoTiltRightInReverse && ui.telemetry.gear == Gear.R

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {

        // ======================== 1. MAIN VIEWPORT ========================
        when (ui.cameraMode) {
            CameraViewMode.TOP_DOWN -> {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, rotation ->
                                userZoom = (userZoom * zoom).coerceIn(0.55f, 2.2f)
                                camRotDeg = (camRotDeg + rotation * 0.5f) % 360f
                            }
                        }
                ) {
                    renderWorld(
                        level = ui.activeLevel,
                        carPose = ui.carPose,
                        telemetry = ui.telemetry,
                        settings = ui.settings,
                        timeOfDay = ui.timeOfDay,
                        weather = ui.weather,
                        camX = smoothCamX,
                        camY = smoothCamY,
                        camRotDeg = camRotDeg,
                        pxPerMeter = effectivePxPerM,
                        animPhase = ui.animPhase,
                        brakeLightOn = ui.brakeLightOn,
                        coachPlan = ui.coachPlan,
                        showSearchTree = ui.showSearchTree,
                        activeGhostPose = if (ui.settings.assistantLevel == AssistantLevel.FULL) activeStep?.endPose else null,
                        activeMirrorHighlight = activeMirrorHighlight,
                        textMeasurer = textMeasurer
                    )
                }
            }
            CameraViewMode.COCKPIT, CameraViewMode.SPLIT -> {
                CockpitViewCanvas(
                    level = ui.activeLevel,
                    carPose = ui.carPose,
                    telemetry = ui.telemetry,
                    settings = ui.settings,
                    timeOfDay = ui.timeOfDay,
                    weather = ui.weather,
                    headYawDeg = ui.headYawDeg,
                    animPhase = ui.animPhase,
                    onHeadLookDrag = { vm.adjustHeadYaw(it) }
                )
            }
        }

        // ======================== 2. LIVE REAL MIRRORS ========================
        if (ui.cameraMode != CameraViewMode.TOP_DOWN) {
            // Rearview center mirror
            MirrorGlassView(
                label = "CENTER",
                side = 0,
                config = ui.settings.centerMirror,
                isAutoTilted = false,
                level = ui.activeLevel,
                carPose = ui.carPose,
                settings = ui.settings,
                timeOfDay = ui.timeOfDay,
                weather = ui.weather,
                isHighlighted = activeMirrorHighlight == "CENTER",
                onAdjustDelta = { dy, dp -> vm.adjustMirror(0, dy, dp) },
                onTap = { vm.setMagnifiedMirror(0) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
                    .width(174.dp)
                    .height(52.dp)
            )
            // Left side mirror
            MirrorGlassView(
                label = "LEFT",
                side = -1,
                config = ui.settings.leftMirror,
                isAutoTilted = false,
                level = ui.activeLevel,
                carPose = ui.carPose,
                settings = ui.settings,
                timeOfDay = ui.timeOfDay,
                weather = ui.weather,
                isHighlighted = activeMirrorHighlight == "LEFT",
                onAdjustDelta = { dy, dp -> vm.adjustMirror(-1, dy, dp) },
                onTap = { vm.setMagnifiedMirror(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp, bottom = 38.dp)
                    .width(126.dp)
                    .height(78.dp)
            )
            // Right side mirror (curb mirror — auto-dips in Reverse!)
            MirrorGlassView(
                label = "RIGHT",
                side = 1,
                config = ui.settings.rightMirror,
                isAutoTilted = isRightAutoTilted,
                level = ui.activeLevel,
                carPose = ui.carPose,
                settings = ui.settings,
                timeOfDay = ui.timeOfDay,
                weather = ui.weather,
                isHighlighted = activeMirrorHighlight == "RIGHT",
                onAdjustDelta = { dy, dp -> vm.adjustMirror(1, dy, dp) },
                onTap = { vm.setMagnifiedMirror(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp, bottom = 38.dp)
                    .width(126.dp)
                    .height(78.dp)
            )

            // Quick shoulder-check head look chips
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 70.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallHudChip("◄ L", ui.headYawDeg < -40f) { vm.setHeadYaw(-95f) }
                SmallHudChip("FWD", abs(ui.headYawDeg) < 15f) { vm.setHeadYaw(0f) }
                SmallHudChip("R ►", ui.headYawDeg > 40f && ui.headYawDeg < 130f) { vm.setHeadYaw(95f) }
                SmallHudChip("BACK", abs(ui.headYawDeg) >= 130f) { vm.setHeadYaw(175f) }
            }
        }

        // ======================== 3. SPLIT / 360° PIP ========================
        if (ui.cameraMode == CameraViewMode.SPLIT || ui.settings.show360Cam) {
            val pipW = if (ui.cameraMode == CameraViewMode.SPLIT) 186.dp else 128.dp
            val pipH = if (ui.cameraMode == CameraViewMode.SPLIT) 124.dp else 98.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 12.dp)
                    .width(pipW)
                    .height(pipH)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, CyanPrimary, RoundedCornerShape(14.dp))
                    .clickable { vm.cycleCameraMode() }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    renderWorld(
                        level = ui.activeLevel,
                        carPose = ui.carPose,
                        telemetry = ui.telemetry,
                        settings = ui.settings,
                        timeOfDay = ui.timeOfDay,
                        weather = ui.weather,
                        camX = ui.carPose.x,
                        camY = ui.carPose.y,
                        camRotDeg = -Math.toDegrees(ui.carPose.yaw.toDouble()).toFloat() - 90f,
                        pxPerMeter = if (ui.settings.show360Cam && ui.cameraMode == CameraViewMode.TOP_DOWN) 18f else 15f,
                        animPhase = ui.animPhase,
                        brakeLightOn = ui.brakeLightOn,
                        coachPlan = ui.coachPlan,
                        showSearchTree = false,
                        activeGhostPose = null,
                        activeMirrorHighlight = null,
                        textMeasurer = textMeasurer
                    )
                }
                Text(
                    if (ui.cameraMode == CameraViewMode.SPLIT) "TOP-DOWN PIP" else "360° CAM",
                    fontFamily = MonoFont, fontSize = 8.sp, color = CyanPrimary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(2.dp).background(Color(0xAA070C14), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)
                )
            }
        }

        // ======================== 4. TOP TRANSLUCENT HUD BAR ========================
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Back, Stage, Sensor Distances
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateGlass)
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onExitToMenu, modifier = Modifier.testTag("hud_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Menu", tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.padding(end = 6.dp)) {
                    Text(ui.activeLevel.title, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextPrimary)
                    Text(
                        "${"%.1f".format(ui.telemetry.speedKmh)} km/h • ${ui.telemetry.gear.label} • Shifts ${ui.telemetry.shiftCount}",
                        fontFamily = MonoFont, fontSize = 9.5.sp, color = CyanPrimary
                    )
                }
                if (ui.settings.showNumericReadouts) {
                    val s = ui.telemetry.sensors
                    val fMin = minOf(s.frontLeftCm, s.frontCenterCm, s.frontRightCm)
                    val rMin = minOf(s.rearLeftCm, s.rearCenterCm, s.rearRightCm)
                    SensorChip("F", fMin)
                    SensorChip("R", rMin)
                    if (ui.activeLevel.bay.curbSide != 0) SensorChip("C", s.curbDistanceCm)
                }
            }

            // Right: One-tap action toggles
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateGlass)
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SmallHudChip(ui.cameraMode.label.uppercase(), false, Modifier.testTag("hud_cam_btn")) { vm.cycleCameraMode() }
                SmallHudChip(if (ui.settings.graphicsMode == GraphicsMode.REALISTIC) "REAL" else "CLEAN", ui.settings.graphicsMode == GraphicsMode.SIMPLE) { vm.toggleGraphicsMode() }
                SmallHudChip(ui.timeOfDay.displayName.take(3).uppercase(), false) { vm.cycleTimeOfDay() }
                SmallHudChip(ui.weather.displayName.take(3).uppercase(), ui.weather != com.example.parkcar.model.WeatherType.CLEAR) { vm.cycleWeather() }
                IconButton(onClick = { vm.toggleMirrorPanel() }, modifier = Modifier.testTag("hud_mirror_btn")) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Mirrors", tint = if (ui.mirrorPanelOpen) CyanPrimary else TextPrimary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { vm.toggleCoachPanel() }, modifier = Modifier.testTag("hud_coach_btn")) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Coach", tint = if (ui.coachPanelOpen) AmberReverse else CyanPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { vm.restartLevel() }, modifier = Modifier.testTag("hud_reset_btn")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = TextPrimary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { vm.setSettingsOpen(true) }, modifier = Modifier.testTag("hud_settings_btn")) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary, modifier = Modifier.size(19.dp))
                }
            }
        }

        // ======================== 5. LIVE ANGLE TELEMETRY STRIP ========================
        if (ui.settings.showNumericReadouts) {
            val t = ui.telemetry
            val rText = if (t.turnRadiusM.isInfinite()) "∞" else "${"%.1f".format(abs(t.turnRadiusM))}m"
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 58.dp, start = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xB8070C14))
                    .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("L:${"%.1f".format(t.leftWheelDeg)}°", fontFamily = MonoFont, fontSize = 9.5.sp, color = CyanPrimary)
                Text("R:${"%.1f".format(t.rightWheelDeg)}°", fontFamily = MonoFont, fontSize = 9.5.sp, color = CyanPrimary)
                Text("RAD:$rText", fontFamily = MonoFont, fontSize = 9.5.sp, color = TextSecondary)
                Text(
                    "ALIGN:${"%.1f".format(t.alignmentErrorDeg)}°",
                    fontFamily = MonoFont,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (abs(t.alignmentErrorDeg) <= 3.5f) EmeraldSafe else AmberReverse
                )
            }
        }

        // Coach Live Callout or Status Banner
        val activeToast = ui.coachCallout.ifBlank { ui.statusBanner.orEmpty() }
        if (activeToast.isNotBlank() && !ui.coachPanelOpen && !ui.mirrorPanelOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (ui.cameraMode == CameraViewMode.TOP_DOWN) 58.dp else 112.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (activeToast.startsWith("STOP")) Color(0xE87F1D1D) else Color(0xE00C1E33))
                    .border(1.dp, if (activeToast.startsWith("STOP")) CoralDanger else CyanPrimary, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(activeToast, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
            }
        }

        // ======================== 6. THUMB CONTROLS ========================
        val scale = ui.settings.controlsScale
        // Left: Multi-turn rotary wheel OR horizontal slider joystick
        if (ui.settings.steeringInputMode == SteeringInputMode.WHEEL) {
            SteeringWheelControl(
                wheelAngleDeg = ui.telemetry.steeringWheelDeg,
                maxAngleDeg = ui.settings.vehicleType.maxSteeringWheelDeg,
                targetAngleDeg = coachTargetSteerDeg,
                sensitivity = ui.settings.steeringSensitivity,
                wheelSize = (146 * scale).dp,
                opacity = ui.settings.controlsOpacity,
                onWheelDeltaDeg = { vm.onSteeringDelta(it) },
                onDragActiveChange = { vm.onSteeringDragActive(it) },
                onCenterTap = { vm.centerSteering() },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 14.dp)
            )
        } else {
            SteeringJoystickControl(
                wheelAngleDeg = ui.telemetry.steeringWheelDeg,
                maxAngleDeg = ui.settings.vehicleType.maxSteeringWheelDeg,
                targetAngleDeg = coachTargetSteerDeg,
                opacity = ui.settings.controlsOpacity,
                onSetAbsoluteDeg = { vm.onSteeringAbsolute(it) },
                onDragActiveChange = { vm.onSteeringDragActive(it) },
                onCenterTap = { vm.centerSteering() },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 22.dp)
            )
        }

        // Bottom Center: Gears OR Park Finish CTA
        if (ui.settings.controlMode == DrivingControlMode.GEARS) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GearSelectorStrip(
                    activeGear = ui.telemetry.gear,
                    rejectedFlash = ui.gearRejectFlash,
                    opacity = ui.settings.controlsOpacity,
                    onSelectGear = { vm.selectGear(it) }
                )
                if (ui.telemetry.insideBay) {
                    Button(
                        onClick = { vm.finishParkingCheck() },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("finish_park_btn")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PARK", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        } else {
            if (ui.telemetry.insideBay) {
                Button(
                    onClick = { vm.finishParkingCheck() },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).height(48.dp).testTag("finish_park_btn")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PARK & SCORE", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Right: Classic Pedals OR 2-Button Direct Mode
        if (ui.settings.controlMode == DrivingControlMode.GEARS) {
            PedalsCluster(
                opacity = ui.settings.controlsOpacity,
                onBrakeChange = { vm.setBrake(it) },
                onThrottleChange = { vm.setThrottle(it) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 14.dp)
            )
        } else {
            TwoButtonDirectCluster(
                powerRatio = ui.telemetry.twoBtnPower,
                showPowerBar = ui.settings.twoBtnShowPowerBar,
                opacity = ui.settings.controlsOpacity,
                onFwdChange = { vm.setTwoBtnFwd(it) },
                onRevChange = { vm.setTwoBtnRev(it) },
                onBrakeChange = { vm.setTwoBtnBrake(it) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 14.dp)
            )
        }

        // ======================== 7. MAGNIFIED MIRROR POPUP ========================
        ui.magnifiedMirror?.let { side ->
            val cfg = when (side) { -1 -> ui.settings.leftMirror; 1 -> ui.settings.rightMirror; else -> ui.settings.centerMirror }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99040810))
                    .clickable { vm.setMagnifiedMirror(null) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MirrorGlassView(
                        label = when (side) { -1 -> "LEFT MIRROR"; 1 -> "RIGHT MIRROR"; else -> "REARVIEW" },
                        side = side,
                        config = cfg,
                        isAutoTilted = side == 1 && isRightAutoTilted,
                        level = ui.activeLevel,
                        carPose = ui.carPose,
                        settings = ui.settings,
                        timeOfDay = ui.timeOfDay,
                        weather = ui.weather,
                        isHighlighted = true,
                        onAdjustDelta = { dy, dp -> vm.adjustMirror(side, dy, dp) },
                        onTap = { vm.setMagnifiedMirror(null) },
                        modifier = Modifier.width(380.dp).height(210.dp)
                    )
                    Text("Drag glass to adjust • Tap outside to close", fontFamily = MonoFont, fontSize = 10.5.sp, color = TextPrimary)
                }
            }
        }

        // ======================== 8. AI COACH DRAWER ========================
        AnimatedVisibility(
            visible = ui.coachPanelOpen,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp, top = 54.dp, bottom = 122.dp)
        ) {
            CoachDrawer(ui, vm)
        }

        // ======================== 9. MIRROR & SEAT DRAWER ========================
        AnimatedVisibility(
            visible = ui.mirrorPanelOpen,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp, top = 54.dp, bottom = 122.dp)
        ) {
            MirrorTuningDrawer(ui, vm)
        }

        // ======================== 10. SETTINGS OVERLAY ========================
        if (ui.settingsOpen) {
            SettingsOverlay(
                settings = ui.settings,
                onUpdate = { vm.updateSettings(it) },
                onDismiss = { vm.setSettingsOpen(false) }
            )
        }

        // ======================== 11. RESULT CARD + STEERING GRAPH ========================
        ui.result?.let { res ->
            ResultOverlay(
                result = res,
                onRetry = { vm.restartLevel() },
                onNext = { vm.nextLevel() },
                onMenu = onExitToMenu
            )
        }
    }
}

@Composable
private fun SensorChip(label: String, cm: Float) {
    val bg = when {
        cm <= 28f -> Color(0xFF7F1D1D)
        cm <= 65f -> Color(0xFF78350F)
        cm <= 140f -> Color(0xFF064E3B)
        else -> Color(0xFF1E293B)
    }
    val col = when {
        cm <= 28f -> Color(0xFFFCA5A5)
        cm <= 65f -> Color(0xFFFDE68A)
        cm <= 140f -> Color(0xFF6EE7B7)
        else -> TextSecondary
    }
    Row(
        modifier = Modifier.background(bg, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = MonoFont, fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
        Text(if (cm >= 299f) ">3m" else "${cm.toInt()}", fontFamily = MonoFont, fontSize = 9.5.sp, color = col, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SmallHudChip(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) CyanPrimary else Color(0xFF1A2638))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = if (active) ObsidianBg else TextPrimary)
    }
}

@Composable
private fun CoachDrawer(ui: GameUiState, vm: GameViewModel) {
    var questionText by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .width(292.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xEE0B1322))
            .border(1.5.dp, AmberReverse.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("AI PARKING COACH", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AmberReverse)
            IconButton(onClick = { vm.toggleCoachPanel() }) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp)) }
        }
        Button(
            onClick = { vm.analyzeWithCoach(openPanel = true, startDemo = false) },
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("coach_analyze_btn")
        ) {
            if (ui.coachAnalyzing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianBg)
            else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("ANALYZE FROM HERE", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }

        val plan = ui.coachPlan
        if (plan != null) {
            Text(plan.summary, fontSize = 11.sp, color = TextPrimary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { vm.toggleDemoPlayback() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberReverse, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(if (ui.coachDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (ui.coachDemoPlaying) "PAUSE" else "DEMO", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                SmallHudChip(if (ui.showSearchTree) "TREE ON" else "TREE", ui.showSearchTree) { vm.toggleSearchTree() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0.25f, 0.5f, 1.0f, 2.0f).forEach { sp ->
                    SmallHudChip("${sp}x", ui.coachDemoSpeed == sp) { vm.setDemoSpeed(sp) }
                }
            }
            plan.steps.forEachIndexed { idx, step ->
                val active = idx == ui.coachGuidedStepIdx
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0xFF0E3A4E) else Color(0xFF141E2F))
                        .border(1.dp, if (active) CyanPrimary else GlassBorder, RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Text("${step.index}. ${step.instruction}", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (step.gear == Gear.R) AmberReverse else CyanPrimary)
                    Text(step.explanation, fontSize = 10.sp, color = TextSecondary)
                    Text("Wheel: ${step.targetSteeringDeg.toInt()}°  •  Mirror: ${step.mirrorFocus}", fontFamily = MonoFont, fontSize = 9.sp, color = EmeraldSafe)
                }
            }
        }

        // Preset & Free-text Coach Q&A answered live from exact world geometry!
        Text("ASK LIVE COACH", fontFamily = MonoFont, fontSize = 10.sp, color = CyanPrimary, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            items(listOf("Closest hazard?", "Which mirror?", "Why not direct?", "Fewer shifts?", "Angles?")) { q ->
                SmallHudChip(q, false) { vm.askCoach(q) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = questionText,
                onValueChange = { questionText = it },
                placeholder = { Text("Ask anything...", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                if (questionText.isNotBlank()) {
                    vm.askCoach(questionText)
                    questionText = ""
                }
            }) {
                Icon(Icons.Rounded.Send, contentDescription = "Ask", tint = CyanPrimary)
            }
        }
        if (ui.coachAnswer.isNotBlank()) {
            Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF112238), RoundedCornerShape(8.dp)).padding(8.dp)) {
                Text(ui.coachAnswer, fontSize = 11.sp, color = TextPrimary)
            }
        }
    }
}

@Composable
private fun MirrorTuningDrawer(ui: GameUiState, vm: GameViewModel) {
    var selectedSide by remember { mutableIntStateOf(1) } // default Right curb mirror!
    val cfg = when (selectedSide) { -1 -> ui.settings.leftMirror; 1 -> ui.settings.rightMirror; else -> ui.settings.centerMirror }

    Column(
        modifier = Modifier
            .width(280.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xEE0B1322))
            .border(1.5.dp, CyanPrimary.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("MIRROR CALIBRATION", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = CyanPrimary)
            IconButton(onClick = { vm.toggleMirrorPanel() }) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectPill("LEFT", selectedSide == -1) { selectedSide = -1 }
            SelectPill("CTR", selectedSide == 0) { selectedSide = 0 }
            SelectPill("RIGHT", selectedSide == 1) { selectedSide = 1 }
        }
        Text("FOV: ${cfg.horizFovDeg.toInt()}°H × ${cfg.vertFovDeg.toInt()}°V", fontFamily = MonoFont, fontSize = 10.sp, color = EmeraldSafe)
        LabeledSlider("Horizontal Yaw", cfg.yawDeg, -28f..28f, "${"%.1f".format(cfg.yawDeg)}°") { v ->
            vm.setMirrorConfig(selectedSide, cfg.copy(yawDeg = (v * 2f).toInt() / 2f))
        }
        LabeledSlider("Vertical Pitch", cfg.pitchDeg, -22f..15f, "${"%.1f".format(cfg.pitchDeg)}°") { v ->
            vm.setMirrorConfig(selectedSide, cfg.copy(pitchDeg = (v * 2f).toInt() / 2f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectPill("Flat (True)", !cfg.convex) { vm.setMirrorConfig(selectedSide, cfg.copy(convex = false)) }
            SelectPill("Convex (Wide)", cfg.convex) { vm.setMirrorConfig(selectedSide, cfg.copy(convex = true)) }
        }
        if (selectedSide == 1) {
            LabeledSlider("Reverse Dip Tilt", cfg.autoTiltDeg, 0f..16f, "${cfg.autoTiltDeg.toInt()}°") {
                vm.setMirrorConfig(1, cfg.copy(autoTiltDeg = it))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectPill("Auto-Align All", false) { vm.autoAlignMirrors() }
            SelectPill("Curb Dip", false) { vm.curbDipRightMirror() }
        }
        ToggleRow("Show Vision Cones", ui.settings.showMirrorCones) {
            vm.updateSettings(ui.settings.copy(showMirrorCones = it))
        }
    }
}

@Composable
private fun ResultOverlay(
    result: ParkingResult,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xC8050911)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF50F1726))
                .border(1.5.dp, if (result.stars == 3) EmeraldSafe else CyanPrimary, RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("PARKED!  •  ${result.score} / 100", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { i ->
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (i < result.stars) GoldStar else Color(0xFF283548),
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                MetricCol("ALIGN", "${"%.1f".format(abs(result.alignmentErrorDeg))}°")
                MetricCol("CURB", "${result.curbDistanceCm.toInt()} cm")
                MetricCol("SHIFTS", "${result.shiftCount}")
                MetricCol("HITS", "${result.hitCount}")
                MetricCol("TIME", "${"%.1f".format(result.elapsedSec)}s")
            }

            // Honest reasons breakdown
            Column(modifier = Modifier.fillMaxWidth().background(Color(0x66070C14), RoundedCornerShape(10.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                result.reasons.take(4).forEach { r ->
                    Text("• $r", fontSize = 11.sp, color = TextSecondary)
                }
            }

            // Post-run Steering Angle Graph (Actual cyan vs Optimal green)
            if (result.steeringHistory.size >= 4) {
                SteeringComparisonGraph(result.steeringHistory, modifier = Modifier.fillMaxWidth().height(74.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onMenu, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = TextPrimary), modifier = Modifier.weight(1f)) {
                    Text("MENU")
                }
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = AmberReverse, contentColor = ObsidianBg), modifier = Modifier.weight(1f)) {
                    Text("RETRY", fontWeight = FontWeight.Bold)
                }
                Button(onClick = onNext, colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg), modifier = Modifier.weight(1f)) {
                    Text("NEXT", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MetricCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CyanPrimary)
        Text(label, fontFamily = MonoFont, fontSize = 9.sp, color = TextSecondary)
    }
}

@Composable
private fun SteeringComparisonGraph(samples: List<SteeringSample>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF070C14)).padding(6.dp)) {
        Text("STEERING ANGLE (°) OVER TIME", fontFamily = MonoFont, fontSize = 8.5.sp, color = TextSecondary)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height * 0.5f
            drawLine(Color(0x33FFFFFF), Offset(0f, midY), Offset(size.width, midY), 1f)
            val dx = size.width / (samples.size - 1).coerceAtLeast(1)
            val pAct = Path()
            val pOpt = Path()
            samples.forEachIndexed { idx, s ->
                val x = idx * dx
                val ya = midY - (s.actualDeg / 500f).coerceIn(-1f, 1f) * (size.height * 0.45f)
                val yo = midY - (s.optimalDeg / 500f).coerceIn(-1f, 1f) * (size.height * 0.45f)
                if (idx == 0) { pAct.moveTo(x, ya); pOpt.moveTo(x, yo) }
                else { pAct.lineTo(x, ya); pOpt.lineTo(x, yo) }
            }
            drawPath(pOpt, EmeraldSafe.copy(alpha = 0.6f), style = Stroke(2f))
            drawPath(pAct, CyanPrimary, style = Stroke(2.5f))
        }
    }
}
