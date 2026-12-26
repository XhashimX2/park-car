package com.example.parkcar.ui.render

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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.parkcar.engine.GeometryEngine
import com.example.parkcar.model.CarPaint
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.CoachPlan
import com.example.parkcar.model.EnvironmentType
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.Gear
import com.example.parkcar.model.GraphicsMode
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.TimeOfDay
import com.example.parkcar.model.Vec2
import com.example.parkcar.model.VehicleType
import com.example.parkcar.model.WeatherType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object TopDownRenderer {

    fun DrawScope.renderWorld(
        level: LevelDef,
        carPose: CarPose,
        telemetry: Telemetry,
        settings: GameSettings,
        timeOfDay: TimeOfDay,
        weather: WeatherType,
        camX: Float,
        camY: Float,
        camRotDeg: Float,
        pxPerMeter: Float,
        animPhase: Float,
        brakeLightOn: Boolean,
        coachPlan: CoachPlan?,
        showSearchTree: Boolean,
        activeGhostPose: CarPose?,
        activeMirrorHighlight: String?,
        textMeasurer: TextMeasurer,
        selectedObstacleId: String? = null,
        isEditor: Boolean = false
    ) {
        val realistic = settings.graphicsMode == GraphicsMode.REALISTIC
        val isNight = timeOfDay == TimeOfDay.NIGHT || level.environment == EnvironmentType.UNDERGROUND
        val asphaltBase = when {
            !realistic -> when (level.environment) {
                EnvironmentType.BEACH -> Color(0xFF3A4452)
                EnvironmentType.UNDERGROUND -> Color(0xFF1F2733)
                else -> Color(0xFF283241)
            }
            level.environment == EnvironmentType.UNDERGROUND -> Color(0xFF171E29)
            level.environment == EnvironmentType.MALL -> Color(0xFF2C3440)
            level.environment == EnvironmentType.OLD_TOWN -> Color(0xFF332F2D)
            level.environment == EnvironmentType.BEACH -> Color(0xFF323942)
            timeOfDay == TimeOfDay.NIGHT -> Color(0xFF141A24)
            timeOfDay == TimeOfDay.SUNSET -> Color(0xFF2A2831)
            timeOfDay == TimeOfDay.DAWN -> Color(0xFF272F3C)
            else -> Color(0xFF2C333E)
        }

        // Fill base asphalt/ground
        drawRect(asphaltBase)

        val cx = size.width * 0.5f
        val cy = size.height * 0.5f

        withTransform({
            translate(cx, cy)
            rotate(camRotDeg, Offset.Zero)
            scale(pxPerMeter, pxPerMeter, Offset.Zero)
            translate(-camX, -camY)
        }) {
            val invPx = 1f / pxPerMeter

            // 1. Environment ground detail & grid lines
            drawEnvironmentSurface(level, realistic, timeOfDay, weather, invPx)

            // 2. Parking bay target markings
            drawParkingBay(level, telemetry.insideBay, realistic, isNight, invPx, animPhase)

            // 3. Mirror Vision Cones & Pillar Occlusion (under cars)
            if (settings.showMirrorCones) {
                drawMirrorCones(carPose, settings, invPx, activeMirrorHighlight)
            }
            if (settings.showPillarOcclusion) {
                drawPillarCones(carPose, settings.vehicleType)
            }

            // 4. Coach Search Tree (optional) & Optimal Gear-Colored Path
            if (coachPlan != null) {
                if (showSearchTree) {
                    for ((pts, valid) in coachPlan.exploredBranches) {
                        if (pts.size < 2) continue
                        val p = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                        }
                        drawPath(
                            path = p,
                            color = if (valid) Color(0x4094A3B8) else Color(0x45EF4444),
                            style = Stroke(width = 1.6f * invPx)
                        )
                    }
                }
                for (step in coachPlan.steps) {
                    if (step.waypoints.size < 2) continue
                    val p = Path().apply {
                        moveTo(step.waypoints[0].x, step.waypoints[0].y)
                        for (i in 1 until step.waypoints.size) lineTo(step.waypoints[i].x, step.waypoints[i].y)
                    }
                    val col = if (step.gear == Gear.R) Color(0xD8F59E0B) else Color(0xD822D3EE)
                    drawPath(
                        path = p,
                        color = col,
                        style = Stroke(
                            width = 3.2f * invPx,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.28f, 0.16f), -animPhase * 0.5f)
                        )
                    )
                    // Numbered ghost car at step end
                    drawGhostCar(step.endPose, settings.vehicleType, col.copy(alpha = 0.25f), col, invPx)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "${step.index}",
                        topLeft = Offset(step.endPose.x - 0.2f, step.endPose.y - 0.25f),
                        style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            // 5. Active target ghost car (Coach Guided / Live Assistant)
            if (activeGhostPose != null && !isEditor) {
                val pulse = 0.45f + 0.2f * sin(animPhase * 4f)
                drawGhostCar(
                    activeGhostPose,
                    settings.vehicleType,
                    Color(0xFF10B981).copy(alpha = 0.16f * pulse),
                    Color(0xFF34D399).copy(alpha = 0.85f),
                    invPx
                )
            }

            // 6. Predicted 4-corner Ackermann swept arcs
            if (settings.showPathLines && !isEditor) {
                drawPredictedArcs(carPose, settings, telemetry, invPx)
            }

            // 7. Sun direction shadow vector
            val sunOffset = when (timeOfDay) {
                TimeOfDay.DAWN -> Offset(0.55f, 0.35f)
                TimeOfDay.NOON -> Offset(0.10f, 0.14f)
                TimeOfDay.SUNSET -> Offset(-0.65f, 0.40f)
                TimeOfDay.NIGHT -> Offset(0.12f, 0.18f)
            }

            // 8. Obstacles (Curbs, Walls, Pillars, Trees, Lamps, Cones, Parked Cars)
            for (obs in level.obstacles) {
                if (obs.knocked) continue
                drawObstacle(
                    obs = obs,
                    realistic = realistic,
                    shadows = settings.shadowsEnabled,
                    isNight = isNight,
                    weather = weather,
                    sunOffset = sunOffset,
                    invPx = invPx,
                    selected = obs.id == selectedObstacleId
                )
            }

            // 9. Headlight cones in night / fog / underground (before player car roof)
            if (realistic && (isNight || weather == WeatherType.FOG || weather == WeatherType.RAIN)) {
                drawHeadlightBeams(carPose, settings.vehicleType, settings.nightBrightness)
            }

            // 10. Player vehicle with exact real-time turning front wheels!
            drawDetailedCar(
                pose = carPose,
                spec = settings.vehicleType,
                paint = settings.carPaint,
                leftWheelDeg = telemetry.leftWheelDeg,
                rightWheelDeg = telemetry.rightWheelDeg,
                brakeLightOn = brakeLightOn,
                reverseLightOn = telemetry.gear == Gear.R,
                headlightsOn = isNight || weather == WeatherType.FOG || weather == WeatherType.RAIN,
                realistic = realistic,
                shadows = settings.shadowsEnabled,
                sunOffset = sunOffset,
                invPx = invPx,
                isPlayer = true,
                reflections = settings.reflectionsEnabled
            )

            // 11. Live color-coded corner proximity arcs (Green > 1m, Amber ~0.5m, Red <= 25cm)
            if (settings.showProximityZones && !isEditor) {
                drawProximityZones(carPose, settings.vehicleType, telemetry, invPx, animPhase)
            }

            // 12. Editor dimension ruler between bay edges
            if (isEditor) {
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(carPose.x - 0.15f, carPose.y - 0.15f),
                    size = Size(0.3f, 0.3f)
                )
            }
        }

        // 13. Screen-space atmospheric tint, streetlight glow, rain & fog overlays
        if (realistic) {
            when (timeOfDay) {
                TimeOfDay.DAWN -> drawRect(
                    Brush.horizontalGradient(listOf(Color(0x28FBBF24), Color(0x10FB923C), Color.Transparent))
                )
                TimeOfDay.SUNSET -> drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color(0x20F97316), Color(0x2A7C3AED)))
                )
                TimeOfDay.NIGHT -> {
                    val alpha = (0.38f - (settings.nightBrightness - 1f) * 0.25f).coerceIn(0.08f, 0.52f)
                    drawRect(Color(0xFF04070D).copy(alpha = alpha))
                }
                else -> {}
            }
            if (level.environment == EnvironmentType.UNDERGROUND) {
                drawRect(Color(0xFF060B12).copy(alpha = 0.28f))
            }
            if (weather == WeatherType.FOG) {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x55CBD5E1), Color(0x99CBD5E1)),
                        center = Offset(cx, cy),
                        radius = size.minDimension * 0.65f
                    )
                )
            }
            if (weather == WeatherType.RAIN) {
                drawRainStreaks(animPhase, Color(0x55BAE6FD))
            }
        }
    }

    private fun DrawScope.drawEnvironmentSurface(
        level: LevelDef,
        realistic: Boolean,
        timeOfDay: TimeOfDay,
        weather: WeatherType,
        invPx: Float
    ) {
        val bayY = level.bay.centerY
        val isSideStreet = level.bay.bayType == com.example.parkcar.model.BayType.PARALLEL_RIGHT ||
            level.bay.bayType == com.example.parkcar.model.BayType.PARALLEL_LEFT

        // Subtle asphalt grain / tile grid (real 1m x 1m metric reference!)
        val gridCol = if (realistic) Color(0x14FFFFFF) else Color(0x1E94A3B8)
        for (x in -22..22 step 2) {
            drawLine(gridCol, Offset(x.toFloat(), -16f), Offset(x.toFloat(), 16f), strokeWidth = 1f * invPx)
        }
        for (y in -14..14 step 2) {
            drawLine(gridCol, Offset(-22f, y.toFloat()), Offset(22f, y.toFloat()), strokeWidth = 1f * invPx)
        }

        // Environment shoulders / sidewalks
        if (level.environment == EnvironmentType.BEACH) {
            drawRect(Color(0xFF9E8A64).copy(alpha = if (realistic) 0.55f else 0.35f), Offset(-24f, 5.8f), Size(48f, 12f))
        } else if (isSideStreet) {
            val side = level.bay.curbSide.takeIf { it != 0 } ?: 1
            val swY = bayY + side * (level.bay.width * 0.5f + 0.25f)
            val sidewalkColor = when (level.environment) {
                EnvironmentType.OLD_TOWN -> Color(0xFF5A5049)
                EnvironmentType.CITY -> Color(0xFF47505E)
                else -> Color(0xFF4E5B66)
            }
            val startY = if (side > 0) swY else swY - 7f
            drawRect(sidewalkColor, Offset(-24f, startY), Size(48f, 7f))
            // Sidewalk slab joints
            for (sx in -22..22 step 2) {
                drawLine(Color(0x30000000), Offset(sx.toFloat(), startY), Offset(sx.toFloat(), startY + 7f), 1.5f * invPx)
            }

            // Center dashed road divider line
            val laneLineY = bayY - side * 2.95f
            drawLine(
                color = if (timeOfDay == TimeOfDay.NIGHT) Color(0x99FBBF24) else Color(0xBBFFFFFF),
                start = Offset(-22f, laneLineY),
                end = Offset(22f, laneLineY),
                strokeWidth = 0.12f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.4f, 1.2f))
            )
        } else {
            // Multi-story mall / underground adjacent empty bay markings
            val bayLine = if (level.environment == EnvironmentType.MALL) Color(0xAAFBBF24) else Color(0x88E2E8F0)
            for (bx in listOf(-5.7f, -2.85f, 2.85f, 5.7f)) {
                drawLine(bayLine, Offset(bx - 1.32f, 0.8f), Offset(bx - 1.32f, 6.0f), 0.1f)
            }
            drawLine(Color(0x44FFFFFF), Offset(-14f, -2.4f), Offset(14f, -2.4f), 0.08f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.0f, 1.0f)))
        }

        // Wet puddle reflections in Rain
        if (realistic && weather == WeatherType.RAIN) {
            drawOval(Color(0x2860A5FA), Offset(-4f, -1.8f), Size(5.5f, 2.4f))
            drawOval(Color(0x24FBBF24), Offset(2.5f, 0.2f), Size(4.2f, 1.9f))
        }
    }

    private fun DrawScope.drawParkingBay(
        level: LevelDef,
        insideBay: Boolean,
        realistic: Boolean,
        isNight: Boolean,
        invPx: Float,
        animPhase: Float
    ) {
        val bay = level.bay
        val pulse = 0.72f + 0.28f * sin(animPhase * 3f)
        val borderColor = when {
            insideBay -> Color(0xFF10B981)
            isNight -> Color(0xFF38BDF8).copy(alpha = pulse)
            else -> Color(0xFF22D3EE)
        }
        val fillColor = if (insideBay) Color(0x3010B981) else Color(0x1E22D3EE)

        withTransform({
            translate(bay.centerX, bay.centerY)
            rotate(Math.toDegrees(bay.targetYaw.toDouble()).toFloat(), Offset.Zero)
        }) {
            val hw = bay.width * 0.5f
            val hl = bay.length * 0.5f
            drawRect(fillColor, Offset(-hl, -hw), Size(bay.length, bay.width))
            drawRect(
                color = borderColor,
                topLeft = Offset(-hl, -hw),
                size = Size(bay.length, bay.width),
                style = Stroke(
                    width = (if (realistic) 0.09f else 0.11f),
                    pathEffect = if (insideBay) null else PathEffect.dashPathEffect(floatArrayOf(0.45f, 0.22f))
                )
            )
            // Forward directional chevron arrow showing exact desired nose heading!
            val arrow = Path().apply {
                moveTo(0.2f, -0.36f)
                lineTo(0.85f, 0f)
                lineTo(0.2f, 0.36f)
            }
            drawPath(arrow, borderColor.copy(alpha = 0.7f), style = Stroke(width = 0.09f, cap = StrokeCap.Round))
            drawLine(borderColor.copy(alpha = 0.5f), Offset(-0.7f, 0f), Offset(0.75f, 0f), 0.06f)

            // Corner ticks
            val tick = 0.35f
            for (sx in listOf(-1f, 1f)) {
                for (sy in listOf(-1f, 1f)) {
                    drawLine(borderColor, Offset(sx * hl, sy * hw), Offset(sx * (hl - tick), sy * hw), 0.14f)
                    drawLine(borderColor, Offset(sx * hl, sy * hw), Offset(sx * hl, sy * (hw - tick)), 0.14f)
                }
            }
        }
    }

    private fun DrawScope.drawMirrorCones(
        pose: CarPose,
        settings: GameSettings,
        invPx: Float,
        highlight: String?
    ) {
        val spec = settings.vehicleType
        val cones = listOf(
            Triple(-1, settings.leftMirror, if (highlight == "LEFT") Color(0x4422D3EE) else Color(0x2222D3EE)),
            Triple(1, settings.rightMirror, if (highlight == "RIGHT") Color(0x4810B981) else Color(0x2210B981)),
            Triple(0, settings.centerMirror, if (highlight == "CENTER") Color(0x40FBBF24) else Color(0x1CFBBF24))
        )
        for ((side, cfg, col) in cones) {
            val tiltPitch = if (side == 1 && settings.autoTiltRightInReverse) cfg.pitchDeg else cfg.pitchDeg
            val pts = GeometryEngine.mirrorConePolygon(pose, spec, side, cfg.yawDeg, tiltPitch, cfg.convex)
            if (pts.size < 3) continue
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                close()
            }
            drawPath(path, col)
            drawPath(path, col.copy(alpha = (col.alpha * 2.5f).coerceAtMost(0.85f)), style = Stroke(width = 1.3f * invPx))
        }
    }

    private fun DrawScope.drawPillarCones(pose: CarPose, spec: VehicleType) {
        val cones = GeometryEngine.pillarOcclusionCones(pose, spec)
        for (tri in cones) {
            if (tri.size < 3) continue
            val path = Path().apply {
                moveTo(tri[0].x, tri[0].y)
                lineTo(tri[1].x, tri[1].y)
                lineTo(tri[2].x, tri[2].y)
                close()
            }
            drawPath(path, Color(0x360F172A))
        }
    }

    private fun DrawScope.drawPredictedArcs(
        pose: CarPose,
        settings: GameSettings,
        telemetry: Telemetry,
        invPx: Float
    ) {
        val isRev = telemetry.gear == Gear.R || telemetry.speedMs < -0.05f
        val arcs = GeometryEngine.predictedArcs(
            pose = pose,
            spec = settings.vehicleType,
            steeringWheelDeg = telemetry.steeringWheelDeg,
            isReverse = isRev,
            lengthM = settings.pathLengthM,
            steps = 16
        )
        val baseCol = if (isRev) Color(0xFFF59E0B) else Color(0xFF22D3EE)
        val alpha = settings.pathOpacity.coerceIn(0.1f, 1f)
        // Outer front & rear corner trajectories (all 4 corners!)
        arcs.forEachIndexed { idx, pts ->
            if (pts.size < 2) return@forEachIndexed
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
            }
            val isLeadCorner = if (isRev) idx >= 2 else idx <= 1
            drawPath(
                path = path,
                color = baseCol.copy(alpha = alpha * if (isLeadCorner) 0.9f else 0.42f),
                style = Stroke(
                    width = (if (isLeadCorner) 2.5f else 1.4f) * invPx,
                    cap = StrokeCap.Round,
                    pathEffect = if (isLeadCorner) null else PathEffect.dashPathEffect(floatArrayOf(0.22f, 0.14f))
                )
            )
        }
    }

    private fun DrawScope.drawGhostCar(
        pose: CarPose,
        spec: VehicleType,
        fill: Color,
        stroke: Color,
        invPx: Float
    ) {
        withTransform({
            translate(pose.x, pose.y)
            rotate(Math.toDegrees(pose.yaw.toDouble()).toFloat(), Offset.Zero)
        }) {
            val left = -spec.rearAxleToRear
            val top = -spec.bodyWidthM * 0.5f
            drawRoundRect(fill, Offset(left, top), Size(spec.lengthM, spec.bodyWidthM), CornerRadius(0.32f, 0.32f))
            drawRoundRect(
                stroke,
                Offset(left, top),
                Size(spec.lengthM, spec.bodyWidthM),
                CornerRadius(0.32f, 0.32f),
                style = Stroke(width = 2.0f * invPx, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.25f, 0.15f)))
            )
        }
    }

    private fun DrawScope.drawObstacle(
        obs: Obstacle,
        realistic: Boolean,
        shadows: Boolean,
        isNight: Boolean,
        weather: WeatherType,
        sunOffset: Offset,
        invPx: Float,
        selected: Boolean
    ) {
        if (obs.kind == ObstacleKind.VEHICLE && obs.vehicleType != null) {
            val spec = obs.vehicleType
            // Obstacle x,y is geometric center; convert to rear-axle origin
            val rx = obs.x - spec.centerOffsetFromRearAxle * cos(obs.yaw)
            val ry = obs.y - spec.centerOffsetFromRearAxle * sin(obs.yaw)
            drawDetailedCar(
                pose = CarPose(rx, ry, obs.yaw),
                spec = spec,
                paint = obs.paint,
                leftWheelDeg = 0f,
                rightWheelDeg = 0f,
                brakeLightOn = false,
                reverseLightOn = false,
                headlightsOn = false,
                realistic = realistic,
                shadows = shadows,
                sunOffset = sunOffset,
                invPx = invPx,
                isPlayer = false,
                reflections = realistic
            )
        } else {
            withTransform({
                translate(obs.x, obs.y)
                rotate(Math.toDegrees(obs.yaw.toDouble()).toFloat(), Offset.Zero)
            }) {
                val hl = obs.length * 0.5f
                val hw = obs.width * 0.5f
                when (obs.kind) {
                    ObstacleKind.CURB -> {
                        val base = if (realistic) Color(0xFF7B8591) else Color(0xFF64748B)
                        drawRect(base, Offset(-hl, -hw), Size(obs.length, obs.width))
                        // Highlighted curb edge facing street
                        drawLine(Color(0xFFCBD5E1), Offset(-hl, -hw), Offset(hl, -hw), 0.10f)
                        drawLine(Color(0xFFCBD5E1), Offset(-hl, hw), Offset(hl, hw), 0.10f)
                        if (realistic) {
                            for (sx in -16..16 step 2) {
                                drawLine(Color(0x44000000), Offset(sx.toFloat(), -hw), Offset(sx.toFloat(), hw), 1.5f * invPx)
                            }
                        }
                    }
                    ObstacleKind.WALL -> {
                        if (shadows && realistic) {
                            drawRect(Color(0x45000000), Offset(-hl + sunOffset.x * 0.4f, -hw + sunOffset.y * 0.4f), Size(obs.length, obs.width))
                        }
                        drawRect(if (realistic) Color(0xFF524B47) else Color(0xFF475569), Offset(-hl, -hw), Size(obs.length, obs.width))
                        drawRect(Color(0xFF94A3B8), Offset(-hl, -hw), Size(obs.length, obs.width), style = Stroke(width = 1.6f * invPx))
                    }
                    ObstacleKind.PILLAR -> {
                        if (shadows && realistic) {
                            drawRect(Color(0x50000000), Offset(-hl + sunOffset.x * 0.5f, -hw + sunOffset.y * 0.5f), Size(obs.length, obs.width))
                        }
                        drawRect(Color(0xFF64748B), Offset(-hl, -hw), Size(obs.length, obs.width))
                        // Hazard yellow/black stripes on concrete mall pillars!
                        drawRect(Color(0xFFF59E0B), Offset(-hl, -hw), Size(obs.length, obs.width), style = Stroke(width = 0.08f))
                        drawLine(Color(0xFF0F172A), Offset(-hl, -hw), Offset(hl, hw), 0.06f)
                        drawLine(Color(0xFF0F172A), Offset(hl, -hw), Offset(-hl, hw), 0.06f)
                    }
                    ObstacleKind.CONE -> {
                        drawCircle(Color(0xFFEA580C), radius = obs.length * 0.5f)
                        drawCircle(Color(0xFFFFFFFF), radius = obs.length * 0.30f, style = Stroke(width = 0.06f))
                        drawCircle(Color(0xFFFB923C), radius = obs.length * 0.14f)
                    }
                    ObstacleKind.LAMP -> {
                        if (isNight || weather == WeatherType.FOG) {
                            drawCircle(
                                brush = Brush.radialGradient(listOf(Color(0x55FBBF24), Color(0x18F59E0B), Color.Transparent), radius = 4.6f),
                                radius = 4.6f
                            )
                        }
                        drawCircle(Color(0xFF94A3B8), radius = 0.19f)
                        drawCircle(Color(0xFFFDE68A), radius = 0.09f)
                    }
                    ObstacleKind.TREE -> {
                        if (shadows && realistic) {
                            drawCircle(Color(0x40000000), radius = 1.15f, center = Offset(sunOffset.x * 0.8f, sunOffset.y * 0.8f))
                        }
                        drawCircle(Color(0xFF14532D), radius = 1.05f)
                        drawCircle(Color(0xFF15803D), radius = 0.80f, center = Offset(-0.18f, -0.15f))
                        drawCircle(Color(0xFF22C55E).copy(alpha = 0.55f), radius = 0.45f, center = Offset(-0.28f, -0.25f))
                    }
                    ObstacleKind.BARRIER -> {
                        drawRect(Color(0xFFEF4444), Offset(-hl, -hw), Size(obs.length, obs.width))
                        drawRect(Color.White, Offset(-hl * 0.5f, -hw), Size(obs.length * 0.25f, obs.width))
                        drawRect(Color.White, Offset(hl * 0.2f, -hw), Size(obs.length * 0.25f, obs.width))
                    }
                    else -> {
                        drawRect(Color(0xFF64748B), Offset(-hl, -hw), Size(obs.length, obs.width))
                    }
                }
                if (selected) {
                    drawRect(Color(0xFF22D3EE), Offset(-hl - 0.12f, -hw - 0.12f), Size(obs.length + 0.24f, obs.width + 0.24f), style = Stroke(2.2f * invPx))
                }
            }
        }
    }

    private fun DrawScope.drawHeadlightBeams(pose: CarPose, spec: VehicleType, brightness: Float) {
        withTransform({
            translate(pose.x, pose.y)
            rotate(Math.toDegrees(pose.yaw.toDouble()).toFloat(), Offset.Zero)
        }) {
            val frontX = spec.rearAxleToFront
            val hW = spec.bodyWidthM * 0.36f
            val reach = 7.5f * brightness.coerceIn(0.6f, 1.4f)
            val beamCol = Color(0x45FEF9C3)
            for (sy in listOf(-hW, hW)) {
                val p = Path().apply {
                    moveTo(frontX, sy - 0.12f)
                    lineTo(frontX + reach, sy - 1.55f)
                    lineTo(frontX + reach, sy + 1.55f)
                    lineTo(frontX, sy + 0.12f)
                    close()
                }
                drawPath(p, Brush.horizontalGradient(listOf(beamCol, Color.Transparent), startX = frontX, endX = frontX + reach))
            }
        }
    }

    private fun DrawScope.drawDetailedCar(
        pose: CarPose,
        spec: VehicleType,
        paint: CarPaint,
        leftWheelDeg: Float,
        rightWheelDeg: Float,
        brakeLightOn: Boolean,
        reverseLightOn: Boolean,
        headlightsOn: Boolean,
        realistic: Boolean,
        shadows: Boolean,
        sunOffset: Offset,
        invPx: Float,
        isPlayer: Boolean,
        reflections: Boolean
    ) {
        withTransform({
            translate(pose.x, pose.y)
            rotate(Math.toDegrees(pose.yaw.toDouble()).toFloat(), Offset.Zero)
        }) {
            val xRear = -spec.rearAxleToRear
            val hW = spec.bodyWidthM * 0.5f
            val hTrack = spec.trackWidthM * 0.5f

            // Ground shadow
            if (shadows && realistic) {
                drawRoundRect(
                    color = Color(0x66000000),
                    topLeft = Offset(xRear + sunOffset.x * 0.32f, -hW + sunOffset.y * 0.32f),
                    size = Size(spec.lengthM, spec.bodyWidthM),
                    cornerRadius = CornerRadius(0.42f, 0.42f)
                )
            }

            // 4 Realistic wheels — front wheels turn at exact individual Ackermann angles!
            val wheelLen = 0.66f
            val wheelWid = 0.24f
            fun drawWheel(wx: Float, wy: Float, steerDeg: Float) {
                rotate(steerDeg, pivot = Offset(wx, wy)) {
                    drawRoundRect(Color(0xFF0F172A), Offset(wx - wheelLen * 0.5f, wy - wheelWid * 0.5f), Size(wheelLen, wheelWid), CornerRadius(0.06f, 0.06f))
                    drawLine(Color(0xFF475569), Offset(wx - 0.16f, wy), Offset(wx + 0.16f, wy), 0.06f)
                }
            }
            drawWheel(spec.wheelbaseM, -hTrack, leftWheelDeg)
            drawWheel(spec.wheelbaseM, +hTrack, rightWheelDeg)
            drawWheel(0f, -hTrack, 0f)
            drawWheel(0f, +hTrack, 0f)

            // Side mirrors (real protruding width!)
            val mX = spec.wheelbaseM - 0.62f
            val mOuter = spec.mirrorWidthM * 0.5f
            drawRoundRect(paint.darkColor, Offset(mX - 0.08f, -mOuter), Size(0.16f, 0.14f), CornerRadius(0.04f, 0.04f))
            drawRoundRect(paint.darkColor, Offset(mX - 0.08f, mOuter - 0.14f), Size(0.16f, 0.14f), CornerRadius(0.04f, 0.04f))

            // Main sculpted body shell
            if (realistic) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(paint.darkColor, paint.bodyColor, paint.accentColor.copy(alpha = 0.85f), paint.bodyColor, paint.darkColor),
                        startY = -hW, endY = hW
                    ),
                    topLeft = Offset(xRear, -hW),
                    size = Size(spec.lengthM, spec.bodyWidthM),
                    cornerRadius = CornerRadius(0.38f, 0.38f)
                )
            } else {
                drawRoundRect(paint.bodyColor, Offset(xRear, -hW), Size(spec.lengthM, spec.bodyWidthM), CornerRadius(0.28f, 0.28f))
            }

            // Cabin windshield / glasshouse / roof
            val cabinRear = xRear + (if (spec == VehicleType.PICKUP) 2.15f else 0.72f)
            val cabinLen = spec.lengthM - (if (spec == VehicleType.PICKUP) 3.45f else 1.85f)
            val cabinHW = hW * 0.80f
            drawRoundRect(
                color = if (realistic) Color(0xCC0F172A) else Color(0xFF1E293B),
                topLeft = Offset(cabinRear, -cabinHW),
                size = Size(cabinLen, cabinHW * 2f),
                cornerRadius = CornerRadius(0.22f, 0.22f)
            )
            // Roof panel
            val roofRear = cabinRear + 0.35f
            val roofLen = (cabinLen - 0.88f).coerceAtLeast(0.6f)
            drawRoundRect(
                color = paint.bodyColor.copy(alpha = 0.96f),
                topLeft = Offset(roofRear, -cabinHW * 0.86f),
                size = Size(roofLen, cabinHW * 1.72f),
                cornerRadius = CornerRadius(0.18f, 0.18f)
            )

            // Gloss reflection highlight strip across hood & roof
            if (realistic && reflections) {
                drawLine(
                    color = Color(0x55FFFFFF),
                    start = Offset(xRear + 0.25f, -hW * 0.42f),
                    end = Offset(spec.rearAxleToFront - 0.28f, -hW * 0.42f),
                    strokeWidth = 0.08f,
                    cap = StrokeCap.Round
                )
                // Hood creases
                val hoodStart = cabinRear + cabinLen + 0.05f
                drawLine(paint.darkColor.copy(alpha = 0.35f), Offset(hoodStart, -hW * 0.55f), Offset(spec.rearAxleToFront - 0.18f, -hW * 0.45f), 0.04f)
                drawLine(paint.darkColor.copy(alpha = 0.35f), Offset(hoodStart, hW * 0.55f), Offset(spec.rearAxleToFront - 0.18f, hW * 0.45f), 0.04f)
            }

            // Headlights & Taillights
            val fX = spec.rearAxleToFront - 0.10f
            val hlColor = if (headlightsOn) Color(0xFFFEF9C3) else Color(0xFFCBD5E1)
            drawRoundRect(hlColor, Offset(fX, -hW + 0.14f), Size(0.09f, 0.34f), CornerRadius(0.04f, 0.04f))
            drawRoundRect(hlColor, Offset(fX, hW - 0.48f), Size(0.09f, 0.34f), CornerRadius(0.04f, 0.04f))

            val tailCol = if (brakeLightOn) Color(0xFFFF2E2E) else Color(0xFF991B1B)
            drawRoundRect(tailCol, Offset(xRear + 0.02f, -hW + 0.14f), Size(0.08f, 0.36f), CornerRadius(0.03f, 0.03f))
            drawRoundRect(tailCol, Offset(xRear + 0.02f, hW - 0.50f), Size(0.08f, 0.36f), CornerRadius(0.03f, 0.03f))
            if (reverseLightOn) {
                drawCircle(Color.White, radius = 0.09f, center = Offset(xRear + 0.04f, -hW + 0.62f))
                drawCircle(Color.White, radius = 0.09f, center = Offset(xRear + 0.04f, hW - 0.62f))
            }

            // Subtle outline distinguishing player car cleanly
            drawRoundRect(
                color = if (isPlayer) Color(0xCC38BDF8) else Color(0x40000000),
                topLeft = Offset(xRear, -hW),
                size = Size(spec.lengthM, spec.bodyWidthM),
                cornerRadius = CornerRadius(0.38f, 0.38f),
                style = Stroke(width = if (isPlayer) 1.6f * invPx else 1.0f * invPx)
            )
        }
    }

    private fun DrawScope.drawProximityZones(
        pose: CarPose,
        spec: VehicleType,
        telemetry: Telemetry,
        invPx: Float,
        animPhase: Float
    ) {
        val s = telemetry.sensors
        val pulse = 0.6f + 0.4f * sin(animPhase * 10f)
        fun arcColor(cm: Float): Color? = when {
            cm > 130f -> null
            cm > 60f -> Color(0xFF10B981).copy(alpha = 0.65f)
            cm > 28f -> Color(0xFFF59E0B).copy(alpha = 0.85f)
            else -> Color(0xFFEF4444).copy(alpha = pulse)
        }

        withTransform({
            translate(pose.x, pose.y)
            rotate(Math.toDegrees(pose.yaw.toDouble()).toFloat(), Offset.Zero)
        }) {
            val fX = spec.rearAxleToFront
            val rX = -spec.rearAxleToRear
            val hW = spec.bodyWidthM * 0.5f

            listOf(
                Triple(Offset(fX + 0.05f, -hW + 0.1f), s.frontLeftCm, -60f),
                Triple(Offset(fX + 0.1f, 0f), s.frontCenterCm, -25f),
                Triple(Offset(fX + 0.05f, hW - 0.1f), s.frontRightCm, 10f),
                Triple(Offset(rX - 0.05f, -hW + 0.1f), s.rearLeftCm, 195f),
                Triple(Offset(rX - 0.1f, 0f), s.rearCenterCm, 155f),
                Triple(Offset(rX - 0.05f, hW - 0.1f), s.rearRightCm, 115f)
            ).forEach { (pt, cm, startAng) ->
                val c = arcColor(cm) ?: return@forEach
                val rad = (cm / 100f).coerceIn(0.22f, 1.0f)
                drawArc(
                    color = c,
                    startAngle = startAng,
                    sweepAngle = 50f,
                    useCenter = false,
                    topLeft = Offset(pt.x - rad, pt.y - rad),
                    size = Size(rad * 2f, rad * 2f),
                    style = Stroke(width = 3.2f * invPx, cap = StrokeCap.Round)
                )
            }
        }
    }

    private fun DrawScope.drawRainStreaks(animPhase: Float, color: Color) {
        val w = size.width
        val h = size.height
        val count = 42
        for (i in 0 until count) {
            val seed = (i * 73 % 100) / 100f
            val x = ((seed * w + animPhase * 120f + i * 31f) % (w + 60f)) - 30f
            val y = (((i * 47 % 100) / 100f) * h + animPhase * 520f) % (h + 60f) - 30f
            drawLine(color, Offset(x, y), Offset(x - 10f, y + 26f), strokeWidth = 1.5f)
        }
    }
}
