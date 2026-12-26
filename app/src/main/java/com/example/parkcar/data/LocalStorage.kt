package com.example.parkcar.data

import android.content.Context
import com.example.parkcar.model.AssistantLevel
import com.example.parkcar.model.BayType
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.DrivingControlMode
import com.example.parkcar.model.EnvironmentType
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.MirrorConfig
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.ParkingBay
import com.example.parkcar.model.ReleaseBehavior
import com.example.parkcar.model.SeatConfig
import com.example.parkcar.model.SteeringInputMode
import com.example.parkcar.model.TimeOfDay
import com.example.parkcar.model.VehicleType
import com.example.parkcar.model.WeatherType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fast, zero-dependency local persistence using SharedPreferences + org.json.
 * Stores settings, campaign star progress, academy mastery seals, and custom maps (plus export/import JSON!).
 */
class LocalStorage(context: Context) {

    private val prefs = context.getSharedPreferences("park_car_prefs_v1", Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings {
        val raw = prefs.getString("settings", null) ?: return GameSettings()
        return try {
            val j = JSONObject(raw)
            GameSettings(
                vehicleType = enumOrDefault(j.optString("vehicleType"), VehicleType.SEDAN),
                carPaint = enumOrDefault(j.optString("carPaint"), CarPaint.COBALT),
                controlMode = enumOrDefault(j.optString("controlMode"), DrivingControlMode.GEARS),
                steeringInputMode = enumOrDefault(j.optString("steeringInputMode"), SteeringInputMode.WHEEL),
                steeringSensitivity = j.optDouble("steeringSensitivity", 1.0).toFloat(),
                steeringReturnRate = j.optDouble("steeringReturnRateV2", 0.0).toFloat(),
                steeringDeadzoneDeg = j.optDouble("steeringDeadzoneDeg", 2.0).toFloat(),
                lockHapticEnabled = j.optBoolean("lockHapticEnabled", true),
                creepFwdSpeedKmh = j.optDouble("creepFwdSpeedKmh", 4.0).toFloat(),
                creepRevSpeedKmh = j.optDouble("creepRevSpeedKmh", 3.0).toFloat(),
                throttleSensitivity = j.optDouble("throttleSensitivity", 1.0).toFloat(),
                brakeSensitivity = j.optDouble("brakeSensitivity", 1.0).toFloat(),
                hillHoldAssist = j.optBoolean("hillHoldAssist", true),
                twoBtnSensitivity = j.optDouble("twoBtnSensitivity", 1.0).toFloat(),
                twoBtnMaxFwdKmh = j.optDouble("twoBtnMaxFwdKmh", 8.0).toFloat(),
                twoBtnMaxRevKmh = j.optDouble("twoBtnMaxRevKmh", 5.5).toFloat(),
                twoBtnRelease = enumOrDefault(j.optString("twoBtnRelease"), ReleaseBehavior.FIRM_BRAKE),
                twoBtnShowPowerBar = j.optBoolean("twoBtnShowPowerBar", true),
                twoBtnLastTapWins = j.optBoolean("twoBtnLastTapWins", false),
                assistantLevel = enumOrDefault(j.optString("assistantLevel"), AssistantLevel.FULL),
                showPathLines = j.optBoolean("showPathLines", true),
                pathLengthM = j.optDouble("pathLengthM", 3.2).toFloat(),
                pathOpacity = j.optDouble("pathOpacity", 0.85).toFloat(),
                showProximityZones = j.optBoolean("showProximityZones", true),
                showNumericReadouts = j.optBoolean("showNumericReadouts", true),
                showMirrorCones = j.optBoolean("showMirrorCones", false),
                showPillarOcclusion = j.optBoolean("showPillarOcclusion", false),
                show360Cam = j.optBoolean("show360Cam", false),
                autoZoomNearBay = j.optBoolean("autoZoomNearBay", true),
                controlsScale = j.optDouble("controlsScale", 1.0).toFloat(),
                controlsOpacity = j.optDouble("controlsOpacity", 0.88).toFloat(),
                leftMirror = readMirror(j.optJSONObject("leftMirror"), MirrorConfig(-14f, -2f, true)),
                rightMirror = readMirror(j.optJSONObject("rightMirror"), MirrorConfig(14f, -4f, true, 9f)),
                centerMirror = readMirror(j.optJSONObject("centerMirror"), MirrorConfig(0f, 1f, false)),
                autoTiltRightInReverse = j.optBoolean("autoTiltRightInReverse", true),
                seat = j.optJSONObject("seat")?.let {
                    SeatConfig(
                        offsetX = it.optDouble("x", 0.0).toFloat(),
                        offsetY = it.optDouble("y", 0.0).toFloat(),
                        offsetZ = it.optDouble("z", 0.0).toFloat(),
                        fovDeg = it.optDouble("fov", 58.0).toFloat()
                    )
                } ?: SeatConfig(),
                graphicsMode = enumOrDefault(j.optString("graphicsMode"), GraphicsMode.REALISTIC),
                shadowsEnabled = j.optBoolean("shadowsEnabled", true),
                reflectionsEnabled = j.optBoolean("reflectionsEnabled", true),
                nightBrightness = j.optDouble("nightBrightness", 1.0).toFloat(),
                engineVolume = j.optDouble("engineVolume", 0.7).toFloat(),
                sensorVolume = j.optDouble("sensorVolume", 0.85).toFloat(),
                ambienceVolume = j.optDouble("ambienceVolume", 0.55).toFloat(),
                alertsVolume = j.optDouble("alertsVolume", 0.8).toFloat(),
                hapticsEnabled = j.optBoolean("hapticsEnabled", true),
                hapticsStrength = j.optDouble("hapticsStrength", 0.85).toFloat()
            )
        } catch (_: Throwable) {
            GameSettings()
        }
    }

    fun saveSettings(s: GameSettings) {
        val j = JSONObject().apply {
            put("vehicleType", s.vehicleType.name)
            put("carPaint", s.carPaint.name)
            put("controlMode", s.controlMode.name)
            put("steeringInputMode", s.steeringInputMode.name)
            put("steeringSensitivity", s.steeringSensitivity)
            put("steeringReturnRateV2", s.steeringReturnRate)
            put("steeringDeadzoneDeg", s.steeringDeadzoneDeg)
            put("lockHapticEnabled", s.lockHapticEnabled)
            put("creepFwdSpeedKmh", s.creepFwdSpeedKmh)
            put("creepRevSpeedKmh", s.creepRevSpeedKmh)
            put("throttleSensitivity", s.throttleSensitivity)
            put("brakeSensitivity", s.brakeSensitivity)
            put("hillHoldAssist", s.hillHoldAssist)
            put("twoBtnSensitivity", s.twoBtnSensitivity)
            put("twoBtnMaxFwdKmh", s.twoBtnMaxFwdKmh)
            put("twoBtnMaxRevKmh", s.twoBtnMaxRevKmh)
            put("twoBtnRelease", s.twoBtnRelease.name)
            put("twoBtnShowPowerBar", s.twoBtnShowPowerBar)
            put("twoBtnLastTapWins", s.twoBtnLastTapWins)
            put("assistantLevel", s.assistantLevel.name)
            put("showPathLines", s.showPathLines)
            put("pathLengthM", s.pathLengthM)
            put("pathOpacity", s.pathOpacity)
            put("showProximityZones", s.showProximityZones)
            put("showNumericReadouts", s.showNumericReadouts)
            put("showMirrorCones", s.showMirrorCones)
            put("showPillarOcclusion", s.showPillarOcclusion)
            put("show360Cam", s.show360Cam)
            put("autoZoomNearBay", s.autoZoomNearBay)
            put("controlsScale", s.controlsScale)
            put("controlsOpacity", s.controlsOpacity)
            put("leftMirror", writeMirror(s.leftMirror))
            put("rightMirror", writeMirror(s.rightMirror))
            put("centerMirror", writeMirror(s.centerMirror))
            put("autoTiltRightInReverse", s.autoTiltRightInReverse)
            put("seat", JSONObject().apply {
                put("x", s.seat.offsetX)
                put("y", s.seat.offsetY)
                put("z", s.seat.offsetZ)
                put("fov", s.seat.fovDeg)
            })
            put("graphicsMode", s.graphicsMode.name)
            put("shadowsEnabled", s.shadowsEnabled)
            put("reflectionsEnabled", s.reflectionsEnabled)
            put("nightBrightness", s.nightBrightness)
            put("engineVolume", s.engineVolume)
            put("sensorVolume", s.sensorVolume)
            put("ambienceVolume", s.ambienceVolume)
            put("alertsVolume", s.alertsVolume)
            put("hapticsEnabled", s.hapticsEnabled)
            put("hapticsStrength", s.hapticsStrength)
        }
        prefs.edit().putString("settings", j.toString()).apply()
    }

    private fun readMirror(o: JSONObject?, def: MirrorConfig): MirrorConfig {
        if (o == null) return def
        return MirrorConfig(
            yawDeg = o.optDouble("yaw", def.yawDeg.toDouble()).toFloat(),
            pitchDeg = o.optDouble("pitch", def.pitchDeg.toDouble()).toFloat(),
            convex = o.optBoolean("convex", def.convex),
            autoTiltDeg = o.optDouble("tilt", def.autoTiltDeg.toDouble()).toFloat()
        )
    }

    private fun writeMirror(m: MirrorConfig): JSONObject = JSONObject().apply {
        put("yaw", m.yawDeg)
        put("pitch", m.pitchDeg)
        put("convex", m.convex)
        put("tilt", m.autoTiltDeg)
    }

    fun loadStars(): Map<String, Int> {
        val raw = prefs.getString("level_stars", null) ?: return emptyMap()
        return try {
            val j = JSONObject(raw)
            val map = mutableMapOf<String, Int>()
            j.keys().forEach { k -> map[k] = j.optInt(k, 0) }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun saveStars(levelId: String, stars: Int) {
        val cur = loadStars().toMutableMap()
        if (stars > (cur[levelId] ?: 0)) {
            cur[levelId] = stars
            prefs.edit().putString("level_stars", JSONObject(cur as Map<*, *>).toString()).apply()
        }
    }

    fun loadAcademySeals(): Set<String> {
        return prefs.getStringSet("academy_seals", emptySet())?.toSet() ?: emptySet()
    }

    fun saveAcademySeal(methodId: String) {
        val next = loadAcademySeals().toMutableSet()
        next.add(methodId)
        prefs.edit().putStringSet("academy_seals", next).apply()
    }

    fun loadCustomMaps(): List<LevelDef> {
        val raw = prefs.getString("custom_maps", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx -> decodeLevel(arr.getJSONObject(idx)) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveCustomMaps(maps: List<LevelDef>) {
        val arr = JSONArray()
        maps.forEach { arr.put(encodeLevel(it)) }
        prefs.edit().putString("custom_maps", arr.toString()).apply()
    }

    fun exportLevelJson(level: LevelDef): String = encodeLevel(level).toString(2)

    fun importLevelJson(json: String): LevelDef? = try {
        decodeLevel(JSONObject(json))?.copy(id = "custom_${System.currentTimeMillis()}", isCustom = true)
    } catch (_: Throwable) {
        null
    }

    private fun encodeLevel(l: LevelDef): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("title", l.title)
        put("subtitle", l.subtitle)
        put("env", l.environment.name)
        put("time", l.defaultTime.name)
        put("weather", l.defaultWeather.name)
        put("slope", l.slopeGrade)
        put("bay", JSONObject().apply {
            put("x", l.bay.centerX); put("y", l.bay.centerY)
            put("len", l.bay.length); put("w", l.bay.width)
            put("yaw", l.bay.targetYaw); put("type", l.bay.bayType.name)
            put("curb", l.bay.curbSide)
        })
        put("start", JSONObject().apply {
            put("x", l.startPose.x); put("y", l.startPose.y); put("yaw", l.startPose.yaw)
        })
        val obsArr = JSONArray()
        l.obstacles.forEach { o ->
            obsArr.put(JSONObject().apply {
                put("id", o.id); put("kind", o.kind.name)
                put("x", o.x); put("y", o.y)
                put("len", o.length); put("w", o.width); put("yaw", o.yaw)
                put("h", o.height); put("paint", o.paint.name)
                put("vt", o.vehicleType?.name ?: "")
                put("label", o.label)
            })
        }
        put("obstacles", obsArr)
    }

    private fun decodeLevel(j: JSONObject): LevelDef? {
        val bayJ = j.optJSONObject("bay") ?: return null
        val startJ = j.optJSONObject("start") ?: return null
        val obsArr = j.optJSONArray("obstacles") ?: JSONArray()
        val obsList = (0 until obsArr.length()).map { i ->
            val o = obsArr.getJSONObject(i)
            val vtName = o.optString("vt", "")
            Obstacle(
                id = o.optString("id", "o_$i"),
                kind = enumOrDefault(o.optString("kind"), ObstacleKind.CONE),
                x = o.optDouble("x", 0.0).toFloat(),
                y = o.optDouble("y", 0.0).toFloat(),
                length = o.optDouble("len", 1.0).toFloat(),
                width = o.optDouble("w", 1.0).toFloat(),
                yaw = o.optDouble("yaw", 0.0).toFloat(),
                height = o.optDouble("h", 1.4).toFloat(),
                vehicleType = if (vtName.isEmpty()) null else enumOrDefault(vtName, VehicleType.SEDAN),
                paint = enumOrDefault(o.optString("paint"), CarPaint.SILVER),
                label = o.optString("label", "Object")
            )
        }
        return LevelDef(
            id = j.optString("id", "custom_0"),
            index = 99,
            title = j.optString("title", "Custom Map"),
            subtitle = j.optString("subtitle", "Imported Map"),
            environment = enumOrDefault(j.optString("env"), EnvironmentType.RESIDENTIAL),
            defaultTime = enumOrDefault(j.optString("time"), TimeOfDay.NOON),
            defaultWeather = enumOrDefault(j.optString("weather"), WeatherType.CLEAR),
            bay = ParkingBay(
                centerX = bayJ.optDouble("x", 0.0).toFloat(),
                centerY = bayJ.optDouble("y", 2.2).toFloat(),
                length = bayJ.optDouble("len", 6.2).toFloat(),
                width = bayJ.optDouble("w", 2.3).toFloat(),
                targetYaw = bayJ.optDouble("yaw", 0.0).toFloat(),
                bayType = enumOrDefault(bayJ.optString("type"), BayType.PARALLEL_RIGHT),
                curbSide = bayJ.optInt("curb", 1)
            ),
            startPose = CarPose(
                x = startJ.optDouble("x", 3.8).toFloat(),
                y = startJ.optDouble("y", -0.6).toFloat(),
                yaw = startJ.optDouble("yaw", 0.0).toFloat()
            ),
            obstacles = obsList,
            slopeGrade = j.optDouble("slope", 0.0).toFloat(),
            isCustom = true
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return try {
            enumValueOf<T>(name)
        } catch (_: Throwable) {
            default
        }
    }
}
