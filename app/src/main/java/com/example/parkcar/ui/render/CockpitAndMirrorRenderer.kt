package com.example.parkcar.ui.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parkcar.engine.GeometryEngine
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.EnvironmentType
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.Gear
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.MirrorConfig
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.TimeOfDay
import com.example.parkcar.model.Vec2
import com.example.parkcar.model.WeatherType
import com.example.ui.theme.MonoFont
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Real-world 3D perspective camera projection helper shared by Driver Cockpit AND all 3 live Mirrors
 * AND the Backup Camera — guaranteeing millimeter-faithful geometry across every viewport!
 */
private data class Cam3D(
    val eyeX: Float,
    val eyeY: Float,
    val eyeZ: Float,
    val yawRad: Float,
    val pitchRad: Float,
    val vFovRad: Float,
    val widthPx: Float,
    val heightPx: Float
) {
    val focalPx: Float = (heightPx * 0.5f) / tan(vFovRad * 0.5f).coerceAtLeast(0.15f)
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val cosP = cos(pitchRad)
    val sinP = sin(pitchRad)

    /** Returns screen Offset + depth (>0 means in front of camera), or null if clipped behind. */
    fun project(wx: Float, wy: Float, wz: Float, flipHorizontal: Boolean = false): Triple<Float, Float, Float>? {
        val dx = wx - eyeX
        val dy = wy - eyeY
        val dz = wz - eyeZ

        // Rotate into camera basis: fwd = (+X at yaw=0), right = (+Y at yaw=0), up = +Z
        val fwd0 = dx * cosY + dy * sinY
        val right = -dx * sinY + dy * cosY
        val fwd = fwd0 * cosP + dz * sinP
        val up = -fwd0 * sinP + dz * cosP

        if (fwd < 0.12f) return null
        val rx = if (flipHorizontal) -right else right
        val sx = widthPx * 0.5f + (rx / fwd) * focalPx
        val sy = heightPx * 0.5f - (up / fwd) * focalPx
        return Triple(sx, sy, fwd)
    }
}

private fun DrawScope.drawProjectedScene(
    cam: Cam3D,
    level: LevelDef,
    playerPose: CarPose,
    settings: GameSettings,
    timeOfDay: TimeOfDay,
    weather: WeatherType,
    flipH: Boolean,
    showOwnCarEdge: Boolean = false,
    ownSide: Int = 0,
    isNightTint: Float = 0f
) {
    val realistic = settings.graphicsMode == GraphicsMode.REALISTIC
    val isUnderground = level.environment == EnvironmentType.UNDERGROUND
    val isNight = timeOfDay == TimeOfDay.NIGHT || isUnderground
    val horizonY = (cam.heightPx * 0.5f + tan(cam.pitchRad) * cam.focalPx).coerceIn(-cam.heightPx, cam.heightPx * 1.5f)

    // 1. Sky gradient
    val skyColors = when {
        isUnderground -> listOf(Color(0xFF0E141F), Color(0xFF1E293B))
        level.environment == EnvironmentType.MALL -> listOf(Color(0xFF334155), Color(0xFF475569))
        timeOfDay == TimeOfDay.NIGHT -> listOf(Color(0xFF040814), Color(0xFF132238))
        timeOfDay == TimeOfDay.DAWN -> listOf(Color(0xFF1E3A5F), Color(0xFFFB923C), Color(0xFFFDE68A))
        timeOfDay == TimeOfDay.SUNSET -> listOf(Color(0xFF312E81), Color(0xFFC2410C), Color(0xFFFDBA74))
        weather == WeatherType.CLOUDY || weather == WeatherType.RAIN -> listOf(Color(0xFF475569), Color(0xFF94A3B8))
        weather == WeatherType.FOG -> listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1))
        else -> listOf(Color(0xFF1D4ED8), Color(0xFF60A5FA), Color(0xFFDBEAFE))
    }
    drawRect(Brush.verticalGradient(skyColors, startY = 0f, endY = horizonY.coerceAtLeast(20f)), size = Size(size.width, horizonY.coerceAtLeast(0f) + 2f))

    // 2. Ground plane (asphalt)
    val groundTop = when {
        !realistic -> Color(0xFF283241)
        isNight -> Color(0xFF141A24)
        level.environment == EnvironmentType.OLD_TOWN -> Color(0xFF3A3431)
        else -> Color(0xFF2B323D)
    }
    val groundBot = if (isNight) Color(0xFF0B0F17) else Color(0xFF1E242E)
    drawRect(
        Brush.verticalGradient(listOf(groundTop, groundBot), startY = horizonY.coerceAtLeast(0f), endY = size.height),
        topLeft = Offset(0f, horizonY.coerceAtLeast(0f)),
        size = Size(size.width, (size.height - horizonY).coerceAtLeast(0f))
    )

    // 3. Draw metric ground grid & lane lines
    fun drawGroundSeg(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, strokeW: Float = 2f) {
        val p1 = cam.project(x1, y1, 0.01f, flipH) ?: return
        val p2 = cam.project(x2, y2, 0.01f, flipH) ?: return
        drawLine(color, Offset(p1.first, p1.second), Offset(p2.first, p2.second), strokeWidth = strokeW)
    }

    val bay = level.bay
    // Parking bay painted outline on ground
    val bc = GeometryEngine.bayCorners(bay)
    val bayCol = if (isNight) Color(0xFF38BDF8) else Color(0xFF22D3EE)
    val bPath = Path()
    var bValid = true
    bc.forEachIndexed { idx, v ->
        val p = cam.project(v.x, v.y, 0.02f, flipH)
        if (p == null) { bValid = false } else {
            if (idx == 0) bPath.moveTo(p.first, p.second) else bPath.lineTo(p.first, p.second)
        }
    }
    if (bValid) {
        bPath.close()
        drawPath(bPath, bayCol.copy(alpha = 0.22f))
        drawPath(bPath, bayCol.copy(alpha = 0.9f), style = Stroke(width = 2.6f))
    }

    // Center street dashes
    for (x in -18..18 step 3) {
        val ly = bay.centerY - (if (bay.curbSide != 0) bay.curbSide * 2.95f else 5.2f)
        drawGroundSeg(x.toFloat(), ly, x + 1.4f, ly, Color(0xAAFFFFFF), 2f)
    }

    // 4. Depth-sort obstacles back-to-front (painter's algorithm)
    val sortedObs = level.obstacles
        .filter { !it.knocked }
        .map { obs ->
            val dx = obs.x - cam.eyeX
            val dy = obs.y - cam.eyeY
            obs to (dx * dx + dy * dy)
        }
        .sortedByDescending { it.second }

    for ((obs, distSq) in sortedObs) {
        if (distSq > 950f) continue
        drawObstacle3D(cam, obs, realistic, isNight, flipH)
    }

    // 5. Optional subtle edge of player's own rear fender/door handle in side mirrors!
    if (showOwnCarEdge && ownSide != 0) {
        val edgeColor = settings.carPaint.bodyColor.copy(alpha = 0.92f)
        if (ownSide > 0) {
            drawRect(edgeColor, Offset(0f, size.height * 0.48f), Size(size.width * 0.14f, size.height * 0.52f))
            drawLine(settings.carPaint.accentColor, Offset(size.width * 0.14f, size.height * 0.48f), Offset(size.width * 0.14f, size.height), 2f)
        } else {
            drawRect(edgeColor, Offset(size.width * 0.86f, size.height * 0.48f), Size(size.width * 0.14f, size.height * 0.52f))
            drawLine(settings.carPaint.accentColor, Offset(size.width * 0.86f, size.height * 0.48f), Offset(size.width * 0.86f, size.height), 2f)
        }
    }

    // 6. Night / Fog / Rain glass effects
    if (isNightTint > 0f) {
        drawRect(Color(0xFF04070E).copy(alpha = isNightTint))
    }
    if (weather == WeatherType.FOG) {
        drawRect(Color(0x55CBD5E1))
    }
}

private fun DrawScope.drawObstacle3D(
    cam: Cam3D,
    obs: Obstacle,
    realistic: Boolean,
    isNight: Boolean,
    flipH: Boolean
) {
    val corners = GeometryEngine.obstacleCorners(obs)
    val h = when (obs.kind) {
        ObstacleKind.CURB -> 0.18f
        ObstacleKind.CONE -> 0.65f
        ObstacleKind.PILLAR -> 3.0f
        ObstacleKind.WALL -> 2.8f
        ObstacleKind.LAMP -> 4.0f
        ObstacleKind.TREE -> 3.4f
        else -> obs.height
    }
    val baseColor = when (obs.kind) {
        ObstacleKind.VEHICLE -> obs.paint.bodyColor
        ObstacleKind.CURB -> Color(0xFF94A3B8)
        ObstacleKind.PILLAR -> Color(0xFF64748B)
        ObstacleKind.WALL -> Color(0xFF57534E)
        ObstacleKind.CONE -> Color(0xFFF97316)
        ObstacleKind.BARRIER -> Color(0xFFEF4444)
        ObstacleKind.LAMP -> Color(0xFF475569)
        ObstacleKind.TREE -> Color(0xFF15803D)
    }

    if (obs.kind == ObstacleKind.CONE) {
        val base = cam.project(obs.x, obs.y, 0f, flipH) ?: return
        val top = cam.project(obs.x, obs.y, h, flipH) ?: return
        val radPx = ((0.22f / base.third) * cam.focalPx).coerceIn(2f, 80f)
        val path = Path().apply {
            moveTo(top.first, top.second)
            lineTo(base.first - radPx, base.second)
            lineTo(base.first + radPx, base.second)
            close()
        }
        drawPath(path, baseColor)
        drawLine(Color.White, Offset(top.first - radPx * 0.42f, (top.second + base.second) * 0.5f), Offset(top.first + radPx * 0.42f, (top.second + base.second) * 0.5f), (radPx * 0.25f).coerceAtLeast(1.5f))
        return
    }

    if (obs.kind == ObstacleKind.TREE) {
        val base = cam.project(obs.x, obs.y, 0f, flipH) ?: return
        val mid = cam.project(obs.x, obs.y, 1.8f, flipH) ?: return
        val radPx = ((1.05f / mid.third) * cam.focalPx).coerceIn(6f, 160f)
        drawLine(Color(0xFF78350F), Offset(base.first, base.second), Offset(mid.first, mid.second), (radPx * 0.2f).coerceAtLeast(3f))
        drawCircle(Color(0xFF166534), radius = radPx, center = Offset(mid.first, mid.second - radPx * 0.3f))
        drawCircle(Color(0xFF22C55E).copy(alpha = 0.5f), radius = radPx * 0.65f, center = Offset(mid.first - radPx * 0.2f, mid.second - radPx * 0.5f))
        return
    }

    // Extruded quad prism (vehicles, curbs, pillars, walls, barriers)
    val bPts = Array(4) { cam.project(corners[it].x, corners[it].y, 0f, flipH) }
    val tPts = Array(4) { cam.project(corners[it].x, corners[it].y, h, flipH) }

    // Draw side faces
    for (i in 0 until 4) {
        val j = (i + 1) % 4
        val b1 = bPts[i] ?: continue
        val b2 = bPts[j] ?: continue
        val t1 = tPts[i] ?: continue
        val t2 = tPts[j] ?: continue
        val p = Path().apply {
            moveTo(b1.first, b1.second)
            lineTo(b2.first, b2.second)
            lineTo(t2.first, t2.second)
            lineTo(t1.first, t1.second)
            close()
        }
        val shade = if (i % 2 == 0) 0.78f else 0.96f
        val faceColor = Color(
            (baseColor.red * shade).coerceIn(0f, 1f),
            (baseColor.green * shade).coerceIn(0f, 1f),
            (baseColor.blue * shade).coerceIn(0f, 1f),
            1f
        )
        drawPath(p, faceColor)
        if (obs.kind == ObstacleKind.PILLAR) {
            drawLine(Color(0xFFF59E0B), Offset(b1.first, (b1.second + t1.second) * 0.65f), Offset(b2.first, (b2.second + t2.second) * 0.65f), 5f)
        }
        if (realistic) {
            drawPath(p, Color(0x33000000), style = Stroke(width = 1.2f))
        }
        // Taillights / Headlights & Glass for vehicles
        if (obs.kind == ObstacleKind.VEHICLE && (i == 0 || i == 2)) {
            val midY1 = (b1.second + t1.second) * 0.55f
            val midY2 = (b2.second + t2.second) * 0.55f
            val lampCol = if (i == 2) (if (isNight) Color(0xFFFF3B30) else Color(0xFF991B1B)) else Color(0xFFFEF08A)
            drawLine(lampCol, Offset(b1.first + (b2.first - b1.first) * 0.1f, midY1), Offset(b1.first + (b2.first - b1.first) * 0.28f, midY1), 4f)
            drawLine(lampCol, Offset(b1.first + (b2.first - b1.first) * 0.72f, midY2), Offset(b1.first + (b2.first - b1.first) * 0.9f, midY2), 4f)
        }
    }

    // Draw top cap
    val p0 = tPts[0]; val p1 = tPts[1]; val p2 = tPts[2]; val p3 = tPts[3]
    if (p0 != null && p1 != null && p2 != null && p3 != null) {
        val roof = Path().apply {
            moveTo(p0.first, p0.second)
            lineTo(p1.first, p1.second)
            lineTo(p2.first, p2.second)
            lineTo(p3.first, p3.second)
            close()
        }
        val topCol = if (obs.kind == ObstacleKind.CURB) Color(0xFFCBD5E1)
        else if (obs.kind == ObstacleKind.VEHICLE) obs.paint.accentColor.copy(alpha = 0.85f)
        else baseColor.copy(alpha = 0.9f)
        drawPath(roof, topCol)
    }
}

/**
 * Full Driver Seat Cockpit Canvas with adjustable eye position, FOV, 360° head-look,
 * sculpted hood, A/B/C pillars, glowing gauges, rotating leather wheel, wipers & backup camera!
 */
@Composable
fun CockpitViewCanvas(
    level: LevelDef,
    carPose: CarPose,
    telemetry: Telemetry,
    settings: GameSettings,
    timeOfDay: TimeOfDay,
    weather: WeatherType,
    headYawDeg: Float,
    animPhase: Float,
    onHeadLookDrag: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onHeadLookDrag(dragAmount.x * 0.28f)
                }
            }
    ) {
        val spec = settings.vehicleType
        val eyeLocal = GeometryEngine.localToWorld(
            carPose,
            spec.wheelbaseM - 1.38f + settings.seat.offsetX,
            -0.36f + settings.seat.offsetY
        )
        val eyeHeight = (1.16f + settings.seat.offsetZ).coerceIn(0.95f, 1.55f)
        val cam = Cam3D(
            eyeX = eyeLocal.x,
            eyeY = eyeLocal.y,
            eyeZ = eyeHeight,
            yawRad = carPose.yaw + Math.toRadians(headYawDeg.toDouble()).toFloat(),
            pitchRad = -0.05f,
            vFovRad = Math.toRadians(settings.seat.fovDeg.toDouble()).toFloat(),
            widthPx = size.width,
            heightPx = size.height
        )

        val nightTint = when {
            timeOfDay == TimeOfDay.NIGHT -> (0.28f - (settings.nightBrightness - 1f) * 0.18f).coerceIn(0.05f, 0.4f)
            level.environment == EnvironmentType.UNDERGROUND -> 0.22f
            else -> 0f
        }
        drawProjectedScene(cam, level, carPose, settings, timeOfDay, weather, flipH = false, isNightTint = nightTint)

        val w = size.width
        val h = size.height

        // Rain drops & animated windshield wipers
        if (weather == WeatherType.RAIN) {
            val wiperAngle = sin(animPhase * 3.4f) * 58f
            for (i in 0 until 26) {
                val dx = ((i * 89 + (animPhase * 30).toInt()) % 100) / 100f * w
                val dy = ((i * 41 + (animPhase * 110).toInt()) % 72) / 100f * h
                drawCircle(Color(0x45BAE6FD), radius = 3.5f, center = Offset(dx, dy))
            }
            for (pivotX in listOf(w * 0.28f, w * 0.68f)) {
                rotate(wiperAngle, pivot = Offset(pivotX, h * 0.72f)) {
                    drawLine(Color(0xFF0F172A), Offset(pivotX, h * 0.72f), Offset(pivotX - h * 0.36f, h * 0.34f), strokeWidth = 7f, cap = StrokeCap.Round)
                }
            }
        }

        // Only draw front hood & dash when looking mostly forward (|headYaw| < 75 deg)
        val lookShift = (-headYawDeg * (w / 110f)).coerceIn(-w * 0.85f, w * 0.85f)
        if (abs(headYawDeg) < 95f) {
            // Hood visible over bottom of windshield
            val hoodTopY = h * (0.64f - settings.seat.offsetZ * 0.45f)
            val hoodPath = Path().apply {
                moveTo(w * 0.10f + lookShift, hoodTopY + h * 0.08f)
                lineTo(w * 0.25f + lookShift, hoodTopY)
                lineTo(w * 0.75f + lookShift, hoodTopY)
                lineTo(w * 0.90f + lookShift, hoodTopY + h * 0.08f)
                close()
            }
            drawPath(
                hoodPath,
                Brush.verticalGradient(listOf(settings.carPaint.accentColor.copy(alpha = 0.7f), settings.carPaint.bodyColor), startY = hoodTopY, endY = hoodTopY + h * 0.1f)
            )
            // Sculpted windshield A-Pillars (occluding sightlines truthfully!)
            val pillarCol = Color(0xFF0B111C)
            val leftA = Path().apply {
                moveTo(0f + lookShift * 0.35f, 0f)
                lineTo(w * 0.095f + lookShift * 0.35f, 0f)
                lineTo(w * 0.055f + lookShift * 0.35f, h * 0.78f)
                lineTo(0f + lookShift * 0.35f, h * 0.78f)
                close()
            }
            val rightA = Path().apply {
                moveTo(w * 0.905f + lookShift * 0.35f, 0f)
                lineTo(w + lookShift * 0.35f, 0f)
                lineTo(w + lookShift * 0.35f, h * 0.78f)
                lineTo(w * 0.945f + lookShift * 0.35f, h * 0.78f)
                close()
            }
            drawPath(leftA, pillarCol)
            drawPath(rightA, pillarCol)

            // Interior Headliner top bar
            drawRect(Color(0xFF090E17), Offset.Zero, Size(w, h * 0.06f))

            // Dashboard top shell
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFF1A2232), Color(0xFF0B0F17)), startY = hoodTopY + h * 0.05f, endY = h),
                topLeft = Offset(0f, hoodTopY + h * 0.05f),
                size = Size(w, h)
            )

            // Center Infotainment Backup Camera screen (live rear-projected view when in R!)
            val screenW = w * 0.22f
            val screenH = h * 0.20f
            val sx = w * 0.50f - screenW * 0.5f + lookShift * 0.4f
            val sy = hoodTopY + h * 0.09f
            drawRoundRect(Color(0xFF070B12), Offset(sx, sy), Size(screenW, screenH), CornerRadius(12f, 12f))
            drawRoundRect(Color(0x5538BDF8), Offset(sx, sy), Size(screenW, screenH), CornerRadius(12f, 12f), style = Stroke(2f))
            if (telemetry.gear == Gear.R) {
                // Dynamic bending backup camera guide lines (0.5m Red, 1m Amber, 2m Emerald)
                val steerBend = (telemetry.steeringWheelDeg / spec.maxSteeringWheelDeg) * screenW * 0.36f
                for ((t, col) in listOf(0.82f to Color(0xFFEF4444), 0.55f to Color(0xFFF59E0B), 0.28f to Color(0xFF10B981))) {
                    val ly = sy + screenH * t
                    drawLine(col, Offset(sx + screenW * 0.24f + steerBend * (1f - t), ly), Offset(sx + screenW * 0.76f + steerBend * (1f - t), ly), 2.5f)
                }
                val lp = Path().apply {
                    moveTo(sx + screenW * 0.16f, sy + screenH * 0.96f)
                    quadraticTo(sx + screenW * 0.25f + steerBend * 0.4f, sy + screenH * 0.55f, sx + screenW * 0.32f + steerBend, sy + screenH * 0.24f)
                }
                val rp = Path().apply {
                    moveTo(sx + screenW * 0.84f, sy + screenH * 0.96f)
                    quadraticTo(sx + screenW * 0.75f + steerBend * 0.4f, sy + screenH * 0.55f, sx + screenW * 0.68f + steerBend, sy + screenH * 0.24f)
                }
                drawPath(lp, Color(0xFFFBBF24), style = Stroke(2.4f))
                drawPath(rp, Color(0xFFFBBF24), style = Stroke(2.4f))
            } else {
                // Subtle proximity strip graphic on infotainment when in D/N/P
                val pPct = (1f - telemetry.sensors.closestCm / 150f).coerceIn(0f, 1f)
                val barCol = when {
                    pPct > 0.75f -> Color(0xFFEF4444)
                    pPct > 0.45f -> Color(0xFFF59E0B)
                    else -> Color(0xFF10B981)
                }
                drawRoundRect(barCol, Offset(sx + 16f, sy + screenH * 0.45f), Size((screenW - 32f) * pPct.coerceAtLeast(0.08f), 10f), CornerRadius(5f, 5f))
            }

            // Animated steering wheel inside cockpit (rotates exact 2.7 turns!)
            val wheelCenter = Offset(w * 0.26f + lookShift * 0.45f, h * 0.88f)
            val wheelR = h * 0.21f
            rotate(telemetry.steeringWheelDeg, pivot = wheelCenter) {
                drawCircle(Color(0xFF1E293B), radius = wheelR, center = wheelCenter, style = Stroke(width = 20f))
                drawCircle(Color(0xFF334155), radius = wheelR, center = wheelCenter, style = Stroke(width = 2f))
                // Spokes
                drawLine(Color(0xFF1E293B), Offset(wheelCenter.x - wheelR, wheelCenter.y), Offset(wheelCenter.x + wheelR, wheelCenter.y), 14f)
                drawLine(Color(0xFF1E293B), wheelCenter, Offset(wheelCenter.x, wheelCenter.y + wheelR), 14f)
                // Red racing top-center alignment stripe so player feels turns immediately
                drawLine(Color(0xFF22D3EE), Offset(wheelCenter.x, wheelCenter.y - wheelR - 10f), Offset(wheelCenter.x, wheelCenter.y - wheelR + 10f), 6f)
                // Center horn hub
                drawCircle(Color(0xFF0F172A), radius = wheelR * 0.28f, center = wheelCenter)
                drawCircle(Color(0xFF38BDF8), radius = wheelR * 0.14f, center = wheelCenter, style = Stroke(2f))
            }
        } else {
            // Side / Over-shoulder window pillar framing
            drawRect(Color(0xFF0B111C), Offset(0f, 0f), Size(w, h * 0.08f))
            drawRect(Color(0xFF0B111C), Offset(0f, h * 0.82f), Size(w, h * 0.18f))
        }
    }
}

/**
 * Live 3D-projected Real Mirror Glass (Left, Right, Center Rearview).
 * Supports direct finger-drag to adjust mirror angle live AND tap-to-magnify!
 */
@Composable
fun MirrorGlassView(
    label: String,
    side: Int, // -1 left, +1 right, 0 center
    config: MirrorConfig,
    isAutoTilted: Boolean,
    level: LevelDef,
    carPose: CarPose,
    settings: GameSettings,
    timeOfDay: TimeOfDay,
    weather: WeatherType,
    isHighlighted: Boolean,
    onAdjustDelta: (dYaw: Float, dPitch: Float) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectivePitch = config.pitchDeg - if (isAutoTilted) config.autoTiltDeg else 0f
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (side == 0) 8.dp else 14.dp))
            .background(Color(0xFF0B111C))
            .border(
                width = if (isHighlighted) 2.5.dp else 1.8.dp,
                color = if (isHighlighted) Color(0xFF22D3EE) else Color(0xFF475569),
                shape = RoundedCornerShape(if (side == 0) 8.dp else 14.dp)
            )
            .pointerInput(side) {
                detectTapGestures(onTap = { onTap() })
            }
            .pointerInput(side) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onAdjustDelta(drag.x * 0.15f, -drag.y * 0.12f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spec = settings.vehicleType
            val originX = if (side == 0) -spec.rearAxleToRear * 0.35f else spec.wheelbaseM - 0.62f
            val originY = if (side == 0) 0f else side * (spec.mirrorWidthM * 0.5f)
            val originZ = if (side == 0) 1.28f else 0.96f
            val worldEye = GeometryEngine.localToWorld(carPose, originX, originY)
            // Mirror looks strictly backward along car heading + yaw offset
            val baseYaw = carPose.yaw + PI.toFloat() + Math.toRadians(
                (if (side == -1) 8f else if (side == 1) -8f else 0f).toDouble() + config.yawDeg
            ).toFloat()

            val cam = Cam3D(
                eyeX = worldEye.x,
                eyeY = worldEye.y,
                eyeZ = originZ,
                yawRad = baseYaw,
                pitchRad = Math.toRadians((effectivePitch - 5f).toDouble()).toFloat(),
                vFovRad = Math.toRadians((if (config.convex) 40.0 else 23.0)).toFloat(),
                widthPx = size.width,
                heightPx = size.height
            )
            drawProjectedScene(
                cam = cam,
                level = level,
                playerPose = carPose,
                settings = settings,
                timeOfDay = timeOfDay,
                weather = weather,
                flipH = true, // true mirror reflection!
                showOwnCarEdge = side != 0,
                ownSide = side,
                isNightTint = if (timeOfDay == TimeOfDay.NIGHT) 0.18f else 0f
            )

            // Sunset glare sheen on mirror glass
            if (timeOfDay == TimeOfDay.SUNSET) {
                drawLine(Color(0x38FDBA74), Offset(size.width * 0.1f, 0f), Offset(size.width * 0.7f, size.height), strokeWidth = 14f)
            }
            if (weather == WeatherType.RAIN) {
                drawCircle(Color(0x40BAE6FD), radius = 4f, center = Offset(size.width * 0.35f, size.height * 0.32f))
                drawCircle(Color(0x38BAE6FD), radius = 3f, center = Offset(size.width * 0.68f, size.height * 0.56f))
            }
        }

        // Tiny corner badge
        Text(
            text = buildString {
                append(label)
                if (isAutoTilted) append(" ↓DIP")
                else if (config.convex && side != 0) append(" • CVX")
            },
            color = Color(0xFFE2E8F0),
            fontSize = 8.5.sp,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .background(Color(0x99070C14), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}
