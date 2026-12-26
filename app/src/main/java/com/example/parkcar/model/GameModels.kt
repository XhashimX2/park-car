package com.example.parkcar.model

import androidx.compose.ui.graphics.Color
import kotlin.math.PI

enum class VehicleType(
    val displayName: String,
    val lengthM: Float,
    val bodyWidthM: Float,
    val mirrorWidthM: Float,
    val wheelbaseM: Float,
    val frontOverhangM: Float,
    val rearOverhangM: Float,
    val trackWidthM: Float,
    val heightM: Float,
    val maxInnerSteerDeg: Float,
    val maxSteeringWheelDeg: Float,
    val massKg: Float
) {
    HATCHBACK(
        displayName = "Hatchback",
        lengthM = 4.10f,
        bodyWidthM = 1.76f,
        mirrorWidthM = 1.98f,
        wheelbaseM = 2.55f,
        frontOverhangM = 0.85f,
        rearOverhangM = 0.70f,
        trackWidthM = 1.50f,
        heightM = 1.46f,
        maxInnerSteerDeg = 39.0f,
        maxSteeringWheelDeg = 460f,
        massKg = 1280f
    ),
    SEDAN(
        displayName = "Sedan",
        lengthM = 4.70f,
        bodyWidthM = 1.82f,
        mirrorWidthM = 2.06f,
        wheelbaseM = 2.75f,
        frontOverhangM = 1.00f,
        rearOverhangM = 0.95f,
        trackWidthM = 1.56f,
        heightM = 1.44f,
        maxInnerSteerDeg = 38.0f,
        maxSteeringWheelDeg = 486f,
        massKg = 1520f
    ),
    SUV(
        displayName = "SUV",
        lengthM = 4.92f,
        bodyWidthM = 1.96f,
        mirrorWidthM = 2.22f,
        wheelbaseM = 2.90f,
        frontOverhangM = 1.02f,
        rearOverhangM = 1.00f,
        trackWidthM = 1.66f,
        heightM = 1.78f,
        maxInnerSteerDeg = 36.5f,
        maxSteeringWheelDeg = 504f,
        massKg = 2120f
    ),
    PICKUP(
        displayName = "Pickup",
        lengthM = 5.38f,
        bodyWidthM = 1.92f,
        mirrorWidthM = 2.20f,
        wheelbaseM = 3.22f,
        frontOverhangM = 0.96f,
        rearOverhangM = 1.20f,
        trackWidthM = 1.62f,
        heightM = 1.84f,
        maxInnerSteerDeg = 35.0f,
        maxSteeringWheelDeg = 540f,
        massKg = 2350f
    );

    /** Distance from rear axle center to front bumper (+x in car-local frame). */
    val rearAxleToFront: Float get() = wheelbaseM + frontOverhangM

    /** Distance from rear axle center to rear bumper (-x in car-local frame). */
    val rearAxleToRear: Float get() = rearOverhangM

    /** Geometric center offset ahead of rear axle along car forward axis. */
    val centerOffsetFromRearAxle: Float get() = (rearAxleToFront - rearAxleToRear) * 0.5f
}

enum class CarPaint(val displayName: String, val bodyHex: Long, val accentHex: Long, val darkHex: Long) {
    COBALT("Cobalt", 0xFF2B6CB0, 0xFF63B3ED, 0xFF1A365D),
    SLATE_BLUE("Slate Blue", 0xFF4F7EA6, 0xFF93C5FD, 0xFF1E3A5F),
    PEARL("Pearl White", 0xFFE2E8F0, 0xFFFFFFFF, 0xFF64748B),
    CRIMSON("Crimson", 0xFFB91C1C, 0xFFFCA5A5, 0xFF450A0A),
    OBSIDIAN("Obsidian", 0xFF1E293B, 0xFF64748B, 0xFF090D16),
    EMERALD("Racing Green", 0xFF0F766E, 0xFF5EEAD4, 0xFF062C2B),
    SILVER("Titanium", 0xFF94A3B8, 0xFFE2E8F0, 0xFF334155),
    AMBER("Desert Gold", 0xFFB45309, 0xFFFCD34D, 0xFF451A03);

    val bodyColor: Color get() = Color(bodyHex)
    val accentColor: Color get() = Color(accentHex)
    val darkColor: Color get() = Color(darkHex)
}

enum class Gear(val label: String) {
    P("P"), R("R"), N("N"), D("D")
}

enum class CameraViewMode(val label: String) {
    TOP_DOWN("Top-Down"),
    COCKPIT("Driver"),
    SPLIT("Split")
}

enum class GraphicsMode(val label: String) {
    SIMPLE("Clean"),
    REALISTIC("Realistic")
}

enum class DrivingControlMode(val label: String) {
    GEARS("P/R/N/D"),
    TWO_BUTTON("2-Button Direct")
}

enum class ReleaseBehavior(val label: String) {
    FIRM_BRAKE("Firm Brake"),
    COAST("Short Coast"),
    INSTANT_STOP("Instant Hold")
}

enum class SteeringInputMode(val label: String) {
    WHEEL("Wheel"),
    JOYSTICK("Slider")
}

enum class AssistantLevel(val label: String) {
    FULL("Full Guide"),
    WARNINGS("Alerts Only"),
    OFF("Solo")
}

enum class EnvironmentType(val displayName: String, val reverbAmount: Float) {
    RESIDENTIAL("Residential Street", 0.08f),
    CITY("Busy City Center", 0.25f),
    MALL("Multi-Story Mall", 0.62f),
    UNDERGROUND("Underground Garage", 0.88f),
    OLD_TOWN("Old Town Alley", 0.55f),
    BEACH("Coastal Lot", 0.04f)
}

enum class TimeOfDay(val displayName: String) {
    DAWN("Dawn"),
    NOON("Noon"),
    SUNSET("Sunset"),
    NIGHT("Night")
}

enum class WeatherType(val displayName: String) {
    CLEAR("Clear"),
    CLOUDY("Cloudy"),
    RAIN("Rain"),
    FOG("Fog")
}

enum class BayType(val displayName: String) {
    PARALLEL_RIGHT("Parallel Right"),
    PARALLEL_LEFT("Parallel Left"),
    PERP_REVERSE("Perpendicular Reverse"),
    PERP_FORWARD("Perpendicular Forward"),
    ANGLED_45("Angled 45°")
}

enum class ObstacleKind(val displayName: String, val isSoft: Boolean = false) {
    VEHICLE("Car"),
    CURB("Curb"),
    WALL("Wall"),
    PILLAR("Pillar"),
    CONE("Cone", isSoft = true),
    BARRIER("Barrier"),
    LAMP("Lamp Post"),
    TREE("Tree")
}

data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)
}

/**
 * World coordinate system (meters):
 * +X = forward down the street / right side in landscape top-down default view
 * +Y = downward on screen (right side of a car heading +X = curb on the right!)
 * Heading `yaw` in radians: 0 = facing +X, +PI/2 = facing +Y (turning right clockwise).
 * Car position `(x, y)` is the center of the REAR AXLE (true Ackermann pivot).
 */
data class CarPose(
    val x: Float,
    val y: Float,
    val yaw: Float
)

data class Obstacle(
    val id: String,
    val kind: ObstacleKind,
    val x: Float, // geometric center X
    val y: Float, // geometric center Y
    val length: Float, // dimension along local X
    val width: Float,  // dimension along local Y
    val yaw: Float = 0f,
    val height: Float = 1.4f,
    val vehicleType: VehicleType? = null,
    val paint: CarPaint = CarPaint.SILVER,
    val label: String = kind.displayName,
    val knocked: Boolean = false,
    val isCurb: Boolean = kind == ObstacleKind.CURB
)

data class ParkingBay(
    val centerX: Float,
    val centerY: Float,
    val length: Float, // along local X (bay axis)
    val width: Float,  // along local Y
    val targetYaw: Float = 0f,
    val bayType: BayType = BayType.PARALLEL_RIGHT,
    val curbSide: Int = 1 // +1 = curb on +Y side (right of yaw=0), -1 = curb on -Y side, 0 = none
)

data class LevelDef(
    val id: String,
    val index: Int,
    val title: String,
    val subtitle: String,
    val environment: EnvironmentType,
    val defaultTime: TimeOfDay,
    val defaultWeather: WeatherType,
    val bay: ParkingBay,
    val startPose: CarPose,
    val obstacles: List<Obstacle>,
    val slopeGrade: Float = 0f, // positive = uphill along +X, m/s^2 gravity pull ~ 9.8 * grade
    val targetTimeSec: Int = 45,
    val maxShiftsForThreeStars: Int = 2,
    val maxCurbCmForThreeStars: Float = 22f,
    val isCustom: Boolean = false,
    val streetHalfWidth: Float = 4.6f,
    val recommendedControl: DrivingControlMode = DrivingControlMode.GEARS,
    val teachingTip: String = ""
)

data class MirrorConfig(
    val yawDeg: Float = 0f,       // horizontal angle offset (-25..+25 deg)
    val pitchDeg: Float = 0f,     // vertical angle offset (-20..+15 deg)
    val convex: Boolean = true,   // flat = true distance, convex = wide FOV
    val autoTiltDeg: Float = 8f   // right mirror dip amount in Reverse
) {
    val horizFovDeg: Float get() = if (convex) 38f else 24f
    val vertFovDeg: Float get() = if (convex) 22f else 14f
}

data class SeatConfig(
    val offsetX: Float = 0f,   // fore/aft (-0.15..+0.15 m)
    val offsetY: Float = 0f,   // left/right (-0.10..+0.10 m)
    val offsetZ: Float = 0f,   // height (-0.12..+0.15 m)
    val fovDeg: Float = 58f    // vertical FOV (45..76 deg)
)

data class GameSettings(
    // Player Car
    val vehicleType: VehicleType = VehicleType.SEDAN,
    val carPaint: CarPaint = CarPaint.COBALT,
    // Controls
    val controlMode: DrivingControlMode = DrivingControlMode.GEARS,
    val steeringInputMode: SteeringInputMode = SteeringInputMode.WHEEL,
    val steeringSensitivity: Float = 1.0f,
    val steeringReturnRate: Float = 0.0f,
    val steeringDeadzoneDeg: Float = 2.0f,
    val lockHapticEnabled: Boolean = true,
    val creepFwdSpeedKmh: Float = 4.0f,
    val creepRevSpeedKmh: Float = 3.0f,
    val throttleSensitivity: Float = 1.0f,
    val brakeSensitivity: Float = 1.0f,
    val hillHoldAssist: Boolean = true,
    // Two-Button Direct Mode
    val twoBtnSensitivity: Float = 1.0f,
    val twoBtnMaxFwdKmh: Float = 8.0f,
    val twoBtnMaxRevKmh: Float = 5.5f,
    val twoBtnRelease: ReleaseBehavior = ReleaseBehavior.FIRM_BRAKE,
    val twoBtnShowPowerBar: Boolean = true,
    val twoBtnLastTapWins: Boolean = false,
    // Assists & Overlays
    val assistantLevel: AssistantLevel = AssistantLevel.FULL,
    val showPathLines: Boolean = true,
    val pathLengthM: Float = 3.2f,
    val pathOpacity: Float = 0.85f,
    val showProximityZones: Boolean = true,
    val showNumericReadouts: Boolean = true,
    val showMirrorCones: Boolean = false,
    val showPillarOcclusion: Boolean = false,
    val show360Cam: Boolean = false,
    val autoZoomNearBay: Boolean = true,
    // Layout
    val controlsScale: Float = 1.0f,
    val controlsOpacity: Float = 0.88f,
    // Mirrors & Seat
    val leftMirror: MirrorConfig = MirrorConfig(yawDeg = -14f, pitchDeg = -2f, convex = true),
    val rightMirror: MirrorConfig = MirrorConfig(yawDeg = 14f, pitchDeg = -4f, convex = true, autoTiltDeg = 9f),
    val centerMirror: MirrorConfig = MirrorConfig(yawDeg = 0f, pitchDeg = 1f, convex = false),
    val autoTiltRightInReverse: Boolean = true,
    val seat: SeatConfig = SeatConfig(),
    // Graphics
    val graphicsMode: GraphicsMode = GraphicsMode.REALISTIC,
    val shadowsEnabled: Boolean = true,
    val reflectionsEnabled: Boolean = true,
    val nightBrightness: Float = 1.0f,
    // Audio & Haptics
    val engineVolume: Float = 0.7f,
    val sensorVolume: Float = 0.85f,
    val ambienceVolume: Float = 0.55f,
    val alertsVolume: Float = 0.8f,
    val hapticsEnabled: Boolean = true,
    val hapticsStrength: Float = 0.85f
)

data class SensorReadings(
    val frontLeftCm: Float = 300f,
    val frontCenterCm: Float = 300f,
    val frontRightCm: Float = 300f,
    val rearLeftCm: Float = 300f,
    val rearCenterCm: Float = 300f,
    val rearRightCm: Float = 300f,
    val sideRightCm: Float = 300f,
    val sideLeftCm: Float = 300f,
    val curbDistanceCm: Float = 300f,
    val closestCm: Float = 300f,
    val closestHazardName: String = "Clear",
    val closestSide: Float = 0f, // -1 left, 0 center, +1 right
    val closestIsFront: Boolean = true,
    val collisionKind: ObstacleKind? = null,
    val collisionId: String? = null,
    val collisionSpeedMs: Float = 0f,
    val wheelTouchingCurb: Boolean = false,
    val wheelClimbedCurb: Boolean = false
)

data class Telemetry(
    val speedKmh: Float = 0f,
    val speedMs: Float = 0f,
    val steeringWheelDeg: Float = 0f, // -max..+max (+ = RIGHT)
    val leftWheelDeg: Float = 0f,
    val rightWheelDeg: Float = 0f,
    val turnRadiusM: Float = Float.POSITIVE_INFINITY,
    val alignmentErrorDeg: Float = 0f,
    val centeringLonCm: Float = 0f,
    val centeringLatCm: Float = 0f,
    val insideBay: Boolean = false,
    val rearSwingDeg: Float = 0f,
    val sensors: SensorReadings = SensorReadings(),
    val shiftCount: Int = 0,
    val hitCount: Int = 0,
    val curbTouchCount: Int = 0,
    val elapsedSec: Float = 0f,
    val twoBtnPower: Float = 0f, // -1..+1
    val gear: Gear = Gear.D
)

data class SteeringSample(
    val timeSec: Float,
    val actualDeg: Float,
    val optimalDeg: Float
)

data class ParkingResult(
    val levelId: String,
    val stars: Int,
    val score: Int,
    val alignmentErrorDeg: Float,
    val curbDistanceCm: Float,
    val centeringLonCm: Float,
    val shiftCount: Int,
    val hitCount: Int,
    val curbTouches: Int,
    val elapsedSec: Float,
    val reasons: List<String>,
    val steeringHistory: List<SteeringSample> = emptyList()
)

data class CoachStep(
    val index: Int,
    val gear: Gear,
    val targetSteeringDeg: Float,
    val distanceM: Float,
    val endPose: CarPose,
    val turnRadiusM: Float,
    val instruction: String,
    val explanation: String,
    val mirrorFocus: String, // "RIGHT", "LEFT", "CENTER", "SHOULDER", "CAMERA"
    val waypoints: List<CarPose> = emptyList()
)

data class CoachPlan(
    val steps: List<CoachStep>,
    val totalShifts: Int,
    val minClearanceCm: Float,
    val targetYawDeg: Float,
    val isEscapePlan: Boolean = false,
    val summary: String = "",
    val exploredBranches: List<Pair<List<CarPose>, Boolean>> = emptyList() // (points, valid)
)

fun normalizeAngleRad(a: Float): Float {
    var r = a
    while (r > PI) r -= (2.0 * PI).toFloat()
    while (r < -PI) r += (2.0 * PI).toFloat()
    return r
}

fun normalizeAngleDeg(d: Float): Float {
    var r = d
    while (r > 180f) r -= 360f
    while (r < -180f) r += 360f
    return r
}
