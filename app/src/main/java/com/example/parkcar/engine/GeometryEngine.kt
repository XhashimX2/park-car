package com.example.parkcar.engine

import com.example.parkcar.model.CarPose
import com.example.parkcar.model.Obstacle
import com.example.parkcar.model.ObstacleKind
import com.example.parkcar.model.ParkingBay
import com.example.parkcar.model.SensorReadings
import com.example.parkcar.model.Vec2
import com.example.parkcar.model.VehicleType
import com.example.parkcar.model.normalizeAngleRad
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

object GeometryEngine {

    /**
     * Exact Ackermann front wheel angles given steering wheel angle (+ = turning RIGHT / +Y clockwise).
     * Returns Pair(leftWheelDeg, rightWheelDeg) and effective bicycle-model center angle in radians.
     */
    fun ackermannAngles(
        spec: VehicleType,
        steeringWheelDeg: Float
    ): Triple<Float, Float, Float> {
        val ratio = (steeringWheelDeg / spec.maxSteeringWheelDeg).coerceIn(-1f, 1f)
        if (abs(ratio) < 0.001f) return Triple(0f, 0f, 0f)

        val innerRad = Math.toRadians((abs(ratio) * spec.maxInnerSteerDeg).toDouble()).toFloat()
        val halfTrack = spec.trackWidthM * 0.5f
        val rInner = spec.wheelbaseM / tan(innerRad.coerceAtLeast(0.001f))
        val rCenter = rInner + halfTrack
        val rOuter = rCenter + halfTrack
        val outerRad = atan(spec.wheelbaseM / rOuter)
        val centerRad = atan(spec.wheelbaseM / rCenter)

        val sign = if (ratio >= 0f) 1f else -1f
        val innerDeg = Math.toDegrees(innerRad.toDouble()).toFloat() * sign
        val outerDeg = Math.toDegrees(outerRad.toDouble()).toFloat() * sign

        // Turning RIGHT (+): right wheel is inner (turns sharper)
        return if (sign > 0f) {
            Triple(outerDeg, innerDeg, centerRad * sign)
        } else {
            Triple(innerDeg, outerDeg, centerRad * sign)
        }
    }

    /** Exact turn radius at rear axle center (meters). Positive = turning right. */
    fun turnRadius(spec: VehicleType, centerSteerRad: Float): Float {
        if (abs(centerSteerRad) < 0.002f) return Float.POSITIVE_INFINITY
        return spec.wheelbaseM / tan(centerSteerRad)
    }

    /** Convert car-local coordinates (origin = rear axle center, +X fwd, +Y right) to world. */
    fun localToWorld(pose: CarPose, lx: Float, ly: Float): Vec2 {
        val c = cos(pose.yaw)
        val s = sin(pose.yaw)
        return Vec2(
            pose.x + lx * c - ly * s,
            pose.y + lx * s + ly * c
        )
    }

    fun worldToLocal(pose: CarPose, wx: Float, wy: Float): Vec2 {
        val dx = wx - pose.x
        val dy = wy - pose.y
        val c = cos(pose.yaw)
        val s = sin(pose.yaw)
        return Vec2(
            dx * c + dy * s,
            -dx * s + dy * c
        )
    }

    /** Exact 4 corners of the car body (FL, FR, RR, RL) in world meters. */
    fun carBodyCorners(pose: CarPose, spec: VehicleType, includeMirrors: Boolean = false): Array<Vec2> {
        val xF = spec.rearAxleToFront
        val xR = -spec.rearAxleToRear
        val hW = (if (includeMirrors) spec.mirrorWidthM else spec.bodyWidthM) * 0.5f
        return arrayOf(
            localToWorld(pose, xF, -hW), // 0: FL
            localToWorld(pose, xF, +hW), // 1: FR
            localToWorld(pose, xR, +hW), // 2: RR
            localToWorld(pose, xR, -hW)  // 3: RL
        )
    }

    /** Side mirror bounding boxes in car world coordinates (exact protruding geometry). */
    fun mirrorPoints(pose: CarPose, spec: VehicleType): Pair<Vec2, Vec2> {
        val mX = spec.wheelbaseM - 0.62f
        val halfMirror = spec.mirrorWidthM * 0.5f
        return localToWorld(pose, mX, -halfMirror) to localToWorld(pose, mX, +halfMirror)
    }

    /** Exact wheel contact centers: FL, FR, RR, RL. */
    fun wheelCenters(pose: CarPose, spec: VehicleType): Array<Vec2> {
        val hT = spec.trackWidthM * 0.5f
        return arrayOf(
            localToWorld(pose, spec.wheelbaseM, -hT), // FL
            localToWorld(pose, spec.wheelbaseM, +hT), // FR
            localToWorld(pose, 0f, +hT),              // RR
            localToWorld(pose, 0f, -hT)               // RL
        )
    }

    /** 4 corners of any rectangular obstacle in world space. */
    fun obstacleCorners(obs: Obstacle): Array<Vec2> {
        val c = cos(obs.yaw)
        val s = sin(obs.yaw)
        val hL = obs.length * 0.5f
        val hW = obs.width * 0.5f
        return arrayOf(
            Vec2(obs.x + hL * c - (-hW) * s, obs.y + hL * s + (-hW) * c),
            Vec2(obs.x + hL * c - (+hW) * s, obs.y + hL * s + (+hW) * c),
            Vec2(obs.x + (-hL) * c - (+hW) * s, obs.y + (-hL) * s + (+hW) * c),
            Vec2(obs.x + (-hL) * c - (-hW) * s, obs.y + (-hL) * s + (-hW) * c)
        )
    }

    fun bayCorners(bay: ParkingBay): Array<Vec2> {
        val c = cos(bay.targetYaw)
        val s = sin(bay.targetYaw)
        val hL = bay.length * 0.5f
        val hW = bay.width * 0.5f
        return arrayOf(
            Vec2(bay.centerX + hL * c - (-hW) * s, bay.centerY + hL * s + (-hW) * c),
            Vec2(bay.centerX + hL * c - (+hW) * s, bay.centerY + hL * s + (+hW) * c),
            Vec2(bay.centerX + (-hL) * c - (+hW) * s, bay.centerY + (-hL) * s + (+hW) * c),
            Vec2(bay.centerX + (-hL) * c - (-hW) * s, bay.centerY + (-hL) * s + (-hW) * c)
        )
    }

    /** SAT intersection test between two convex quads. Returns penetration depth (<= 0 means separated). */
    fun satOverlap(a: Array<Vec2>, b: Array<Vec2>): Float {
        var minOverlap = Float.POSITIVE_INFINITY
        val quads = arrayOf(a, b)
        for (q in quads) {
            for (i in 0 until 4) {
                val p1 = q[i]
                val p2 = q[(i + 1) % 4]
                val ax = -(p2.y - p1.y)
                val ay = p2.x - p1.x
                val len = hypot(ax, ay)
                if (len < 1e-6f) continue
                val nx = ax / len
                val ny = ay / len

                var minA = Float.POSITIVE_INFINITY
                var maxA = Float.NEGATIVE_INFINITY
                for (v in a) {
                    val d = v.x * nx + v.y * ny
                    if (d < minA) minA = d
                    if (d > maxA) maxA = d
                }

                var minB = Float.POSITIVE_INFINITY
                var maxB = Float.NEGATIVE_INFINITY
                for (v in b) {
                    val d = v.x * nx + v.y * ny
                    if (d < minB) minB = d
                    if (d > maxB) maxB = d
                }

                val overlap = min(maxA, maxB) - max(minA, minB)
                if (overlap <= 0f) return -1f
                if (overlap < minOverlap) minOverlap = overlap
            }
        }
        return minOverlap
    }

    private fun pointToSegmentDist(p: Vec2, a: Vec2, b: Vec2): Float {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val wx = p.x - a.x
        val wy = p.y - a.y
        val c1 = wx * vx + wy * vy
        if (c1 <= 0f) return hypot(p.x - a.x, p.y - a.y)
        val c2 = vx * vx + vy * vy
        if (c2 <= c1) return hypot(p.x - b.x, p.y - b.y)
        val t = c1 / c2
        return hypot(p.x - (a.x + t * vx), p.y - (a.y + t * vy))
    }

    fun pointToQuadDist(p: Vec2, quad: Array<Vec2>): Float {
        var best = Float.POSITIVE_INFINITY
        for (i in 0 until 4) {
            val d = pointToSegmentDist(p, quad[i], quad[(i + 1) % 4])
            if (d < best) best = d
        }
        return best
    }

    fun pointInQuad(p: Vec2, quad: Array<Vec2>): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            val cross = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
            if (abs(cross) > 1e-6f) {
                val s = if (cross > 0f) 1 else -1
                if (sign == 0) sign = s else if (sign != s) return false
            }
        }
        return true
    }

    fun quadToQuadDist(a: Array<Vec2>, b: Array<Vec2>): Float {
        if (satOverlap(a, b) > 0f) return 0f
        var best = Float.POSITIVE_INFINITY
        for (p in a) {
            val d = pointToQuadDist(p, b)
            if (d < best) best = d
        }
        for (p in b) {
            val d = pointToQuadDist(p, a)
            if (d < best) best = d
        }
        return best
    }

    /** Fast collision check for path planner with customizable safety margin (meters). */
    fun collidesWithMargin(
        pose: CarPose,
        spec: VehicleType,
        obstacles: List<Obstacle>,
        marginM: Float = 0.04f,
        ignoreCurbSoft: Boolean = false
    ): Boolean {
        val xF = spec.rearAxleToFront + marginM
        val xR = -spec.rearAxleToRear - marginM
        val hW = spec.bodyWidthM * 0.5f + marginM
        val corners = arrayOf(
            localToWorld(pose, xF, -hW),
            localToWorld(pose, xF, +hW),
            localToWorld(pose, xR, +hW),
            localToWorld(pose, xR, -hW)
        )
        for (obs in obstacles) {
            if (obs.knocked) continue
            if (ignoreCurbSoft && obs.isCurb) continue
            // Quick bounding circle reject
            val cPos = localToWorld(pose, spec.centerOffsetFromRearAxle, 0f)
            val maxR = hypot(spec.lengthM, spec.bodyWidthM) * 0.5f + hypot(obs.length, obs.width) * 0.5f + marginM + 0.1f
            if (hypot(cPos.x - obs.x, cPos.y - obs.y) > maxR) continue
            val oc = obstacleCorners(obs)
            if (satOverlap(corners, oc) > 0f) return true
        }
        return false
    }

    /** Compute detailed ultrasonic readings for all corners, sides, curb, and collisions. */
    fun computeSensors(
        pose: CarPose,
        spec: VehicleType,
        obstacles: List<Obstacle>,
        speedMs: Float
    ): SensorReadings {
        val body = carBodyCorners(pose, spec, includeMirrors = false)
        val bodyMirrors = carBodyCorners(pose, spec, includeMirrors = true)
        val mirrors = mirrorPoints(pose, spec)
        val wheels = wheelCenters(pose, spec)

        // Probe points on car perimeter
        val pFL = body[0]
        val pFR = body[1]
        val pRR = body[2]
        val pRL = body[3]
        val pFC = localToWorld(pose, spec.rearAxleToFront, 0f)
        val pRC = localToWorld(pose, -spec.rearAxleToRear, 0f)
        val pSR = localToWorld(pose, spec.centerOffsetFromRearAxle, spec.bodyWidthM * 0.5f)
        val pSL = localToWorld(pose, spec.centerOffsetFromRearAxle, -spec.bodyWidthM * 0.5f)

        var fl = 3.0f; var fc = 3.0f; var fr = 3.0f
        var rl = 3.0f; var rc = 3.0f; var rr = 3.0f
        var sr = 3.0f; var sl = 3.0f
        var curbDist = 3.0f
        var closest = 3.0f
        var closestName = "Clear"
        var closestSide = 0f
        var closestIsFront = true

        var colKind: ObstacleKind? = null
        var colId: String? = null
        var wheelTouchCurb = false
        var wheelClimbCurb = false

        for (obs in obstacles) {
            if (obs.knocked) continue
            val oc = obstacleCorners(obs)

            if (obs.isCurb) {
                val dRightW = min(pointToQuadDist(wheels[1], oc), pointToQuadDist(wheels[2], oc))
                val dLeftW = min(pointToQuadDist(wheels[0], oc), pointToQuadDist(wheels[3], oc))
                val tireOuterHalf = 0.12f
                val minCurbW = min(dRightW, dLeftW) - tireOuterHalf
                if (minCurbW < curbDist) curbDist = minCurbW.coerceAtLeast(0f)

                val anyWheelIn = wheels.any { pointInQuad(it, oc) }
                if (anyWheelIn) {
                    wheelClimbCurb = true
                    wheelTouchCurb = true
                    curbDist = 0f
                    if (colKind == null) {
                        colKind = ObstacleKind.CURB
                        colId = obs.id
                    }
                } else if (minCurbW <= 0.03f) {
                    wheelTouchCurb = true
                }
            } else {
                val overlap = satOverlap(body, oc)
                if (overlap > 0.015f) {
                    if (colKind == null || obs.kind != ObstacleKind.CONE) {
                        colKind = obs.kind
                        colId = obs.id
                    }
                } else {
                    // Check side mirrors explicitly with exact protruding points
                    val mHitL = pointInQuad(mirrors.first, oc)
                    val mHitR = pointInQuad(mirrors.second, oc)
                    if (mHitL || mHitR) {
                        if (colKind == null) {
                            colKind = obs.kind
                            colId = obs.id
                        }
                    }
                }
            }

            // Distance to each perimeter sensor
            val dFL = pointToQuadDist(pFL, oc)
            val dFC = pointToQuadDist(pFC, oc)
            val dFR = pointToQuadDist(pFR, oc)
            val dRL = pointToQuadDist(pRL, oc)
            val dRC = pointToQuadDist(pRC, oc)
            val dRR = pointToQuadDist(pRR, oc)
            val dSR = pointToQuadDist(pSR, oc)
            val dSL = pointToQuadDist(pSL, oc)

            if (dFL < fl) fl = dFL
            if (dFC < fc) fc = dFC
            if (dFR < fr) fr = dFR
            if (dRL < rl) rl = dRL
            if (dRC < rc) rc = dRC
            if (dRR < rr) rr = dRR
            if (dSR < sr) sr = dSR
            if (dSL < sl) sl = dSL

            // Closest solid hazard tracking
            val bodyDist = if (obs.isCurb) {
                min(pointToQuadDist(wheels[1], oc), pointToQuadDist(wheels[2], oc)) - 0.11f
            } else {
                quadToQuadDist(bodyMirrors, oc)
            }
            if (bodyDist < closest) {
                closest = bodyDist.coerceAtLeast(0f)
                closestName = obs.label
                val localObs = worldToLocal(pose, obs.x, obs.y)
                closestIsFront = localObs.x >= spec.centerOffsetFromRearAxle
                closestSide = (localObs.y / 1.5f).coerceIn(-1f, 1f)
            }
        }

        // Convert to cm capped at 300cm for crisp display
        return SensorReadings(
            frontLeftCm = (fl * 100f).coerceIn(0f, 300f),
            frontCenterCm = (fc * 100f).coerceIn(0f, 300f),
            frontRightCm = (fr * 100f).coerceIn(0f, 300f),
            rearLeftCm = (rl * 100f).coerceIn(0f, 300f),
            rearCenterCm = (rc * 100f).coerceIn(0f, 300f),
            rearRightCm = (rr * 100f).coerceIn(0f, 300f),
            sideRightCm = (sr * 100f).coerceIn(0f, 300f),
            sideLeftCm = (sl * 100f).coerceIn(0f, 300f),
            curbDistanceCm = (curbDist * 100f).coerceIn(0f, 300f),
            closestCm = (closest * 100f).coerceIn(0f, 300f),
            closestHazardName = closestName,
            closestSide = closestSide,
            closestIsFront = closestIsFront,
            collisionKind = colKind,
            collisionId = colId,
            collisionSpeedMs = abs(speedMs),
            wheelTouchingCurb = wheelTouchCurb,
            wheelClimbedCurb = wheelClimbCurb
        )
    }

    /** Compute forward/reverse Ackermann step using exact bicycle kinematics. */
    fun integrateBicycleStep(
        pose: CarPose,
        spec: VehicleType,
        distanceM: Float,
        centerSteerRad: Float
    ): CarPose {
        if (abs(distanceM) < 1e-6f) return pose
        if (abs(centerSteerRad) < 1e-4f) {
            return CarPose(
                x = pose.x + distanceM * cos(pose.yaw),
                y = pose.y + distanceM * sin(pose.yaw),
                yaw = pose.yaw
            )
        }
        val dYaw = (distanceM / spec.wheelbaseM) * tan(centerSteerRad)
        val r = spec.wheelbaseM / tan(centerSteerRad)
        val newYaw = normalizeAngleRad(pose.yaw + dYaw)
        return CarPose(
            x = pose.x + r * (sin(newYaw) - sin(pose.yaw)),
            y = pose.y - r * (cos(newYaw) - cos(pose.yaw)),
            yaw = newYaw
        )
    }

    /** Predicted swept arcs for left/right front & rear corners. */
    fun predictedArcs(
        pose: CarPose,
        spec: VehicleType,
        steeringWheelDeg: Float,
        isReverse: Boolean,
        lengthM: Float,
        steps: Int = 18
    ): List<List<Vec2>> {
        val (_, _, centerRad) = ackermannAngles(spec, steeringWheelDeg)
        val sign = if (isReverse) -1f else 1f
        val dStep = (lengthM / steps) * sign
        val out = List(4) { ArrayList<Vec2>(steps + 1) }
        var cur = pose
        val corners0 = carBodyCorners(cur, spec, includeMirrors = false)
        for (c in 0..3) out[c].add(corners0[c])
        for (i in 1..steps) {
            cur = integrateBicycleStep(cur, spec, dStep, centerRad)
            val corners = carBodyCorners(cur, spec, includeMirrors = false)
            for (c in 0..3) out[c].add(corners[c])
        }
        return out
    }

    /** Compute bay alignment error (°) and longitudinal/lateral centering error (cm). */
    fun bayAlignment(pose: CarPose, spec: VehicleType, bay: ParkingBay): Triple<Float, Float, Boolean> {
        val centerWorld = localToWorld(pose, spec.centerOffsetFromRearAxle, 0f)
        val dx = centerWorld.x - bay.centerX
        val dy = centerWorld.y - bay.centerY
        val c = cos(bay.targetYaw)
        val s = sin(bay.targetYaw)
        val lonErrorM = dx * c + dy * s
        val latErrorM = -dx * s + dy * c
        // Allow facing either direction in parallel bays if angle near 180? Keep strict forward heading:
        val yawErrRad = normalizeAngleRad(pose.yaw - bay.targetYaw)
        val yawErrDeg = Math.toDegrees(yawErrRad.toDouble()).toFloat()
        val insideLon = abs(lonErrorM) <= (bay.length - spec.lengthM) * 0.5f + 0.55f
        val insideLat = abs(latErrorM) <= (bay.width - spec.bodyWidthM) * 0.5f + 0.45f
        return Triple(yawErrDeg, lonErrorM * 100f, insideLon && insideLat)
    }

    fun bayLateralErrorCm(pose: CarPose, spec: VehicleType, bay: ParkingBay): Float {
        val centerWorld = localToWorld(pose, spec.centerOffsetFromRearAxle, 0f)
        val dx = centerWorld.x - bay.centerX
        val dy = centerWorld.y - bay.centerY
        val c = cos(bay.targetYaw)
        val s = sin(bay.targetYaw)
        return (-dx * s + dy * c) * 100f
    }

    /**
     * Exact ground-projected mirror vision cone polygon (world coords) for Top-Down visualization.
     * Moves live when mirror yaw/pitch/convexity changes!
     */
    fun mirrorConePolygon(
        pose: CarPose,
        spec: VehicleType,
        side: Int, // -1 left, +1 right, 0 center
        yawOffsetDeg: Float,
        pitchOffsetDeg: Float,
        convex: Boolean
    ): List<Vec2> {
        val originLocalX = if (side == 0) spec.rearAxleToRear * -0.4f else spec.wheelbaseM - 0.62f
        val originLocalY = if (side == 0) 0f else side * (spec.mirrorWidthM * 0.5f)
        val baseAngle = when (side) {
            -1 -> Math.PI.toFloat() - 0.22f
            1 -> Math.PI.toFloat() + 0.22f
            else -> Math.PI.toFloat()
        }
        val fovHalfRad = Math.toRadians((if (convex) 20.0 else 12.5)).toFloat()
        // Lowering pitch pulls ground coverage closer
        val reachM = (10.5f + pitchOffsetDeg * 0.35f).coerceIn(3.5f, 14f)
        val aimRad = baseAngle + Math.toRadians(yawOffsetDeg.toDouble()).toFloat()

        val p0 = localToWorld(pose, originLocalX, originLocalY)
        val pts = mutableListOf(p0)
        val steps = 8
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val ang = aimRad - fovHalfRad + t * fovHalfRad * 2f
            val end = localToWorld(pose, originLocalX + cos(ang) * reachM, originLocalY + sin(ang) * reachM)
            pts.add(end)
        }
        return pts
    }

    /** A-pillar / C-pillar occlusion shadow wedges from driver's eye in world coords. */
    fun pillarOcclusionCones(pose: CarPose, spec: VehicleType): List<List<Vec2>> {
        val eye = localToWorld(pose, spec.wheelbaseM - 1.38f, -0.36f)
        val pillars = listOf(
            // A-pillar left & right, C-pillar left & right
            Pair(localToWorld(pose, spec.wheelbaseM - 0.52f, -spec.bodyWidthM * 0.45f), 0.08f),
            Pair(localToWorld(pose, spec.wheelbaseM - 0.52f, spec.bodyWidthM * 0.45f), 0.09f),
            Pair(localToWorld(pose, -spec.rearAxleToRear + 0.52f, -spec.bodyWidthM * 0.44f), 0.14f),
            Pair(localToWorld(pose, -spec.rearAxleToRear + 0.52f, spec.bodyWidthM * 0.44f), 0.14f)
        )
        return pillars.map { (pPos, halfWidthRad) ->
            val baseAng = kotlin.math.atan2(pPos.y - eye.y, pPos.x - eye.x)
            val reach = 10f
            listOf(
                pPos,
                Vec2(eye.x + cos(baseAng - halfWidthRad) * reach, eye.y + sin(baseAng - halfWidthRad) * reach),
                Vec2(eye.x + cos(baseAng + halfWidthRad) * reach, eye.y + sin(baseAng + halfWidthRad) * reach)
            )
        }
    }
}
