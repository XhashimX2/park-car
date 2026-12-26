package com.example.parkcar.engine

import com.example.parkcar.model.BayType
import com.example.parkcar.model.CarPose
import com.example.parkcar.model.CoachPlan
import com.example.parkcar.model.CoachStep
import com.example.parkcar.model.Gear
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.ParkingBay
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.VehicleType
import com.example.parkcar.model.normalizeAngleRad
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

object ParkingCoach {

    /** Target rear-axle pose when centered cleanly inside `bay`. */
    fun targetPoseForBay(bay: ParkingBay, spec: VehicleType): CarPose {
        val offset = spec.centerOffsetFromRearAxle
        return CarPose(
            x = bay.centerX - offset * cos(bay.targetYaw),
            y = bay.centerY - offset * sin(bay.targetYaw),
            yaw = bay.targetYaw
        )
    }

    private data class Node(
        val pose: CarPose,
        val g: Float,
        val f: Float,
        val gear: Gear,
        val steerRatio: Float,
        val parent: Node?,
        val stepDist: Float
    )

    private fun stateKey(pose: CarPose, gear: Gear): Long {
        val ix = (pose.x * 2.5f).roundToInt() + 500
        val iy = (pose.y * 2.5f).roundToInt() + 500
        val ia = (Math.toDegrees(normalizeAngleRad(pose.yaw).toDouble()) / 7.5).roundToInt() + 50
        val ig = if (gear == Gear.R) 1 else 0
        return (ix.toLong() shl 40) or (iy.toLong() shl 24) or (ia.toLong() shl 8) or ig.toLong()
    }

    /**
     * Real kinematic Hybrid A* planner running from ANY car pose and angle!
     * Prefers fewer gear shifts and wide clearance over cutting corners.
     */
    fun planFromPose(
        startPose: CarPose,
        spec: VehicleType,
        level: LevelDef,
        preferSafeMargin: Boolean = true
    ): CoachPlan {
        val goal = targetPoseForBay(level.bay, spec)
        val margin = if (preferSafeMargin) 0.14f else 0.05f
        val obstacles = level.obstacles

        // Already parked?
        val initDist = hypot(startPose.x - goal.x, startPose.y - goal.y)
        val initYawDeg = abs(Math.toDegrees(normalizeAngleRad(startPose.yaw - goal.yaw).toDouble())).toFloat()
        if (initDist < 0.25f && initYawDeg < 3.5f) {
            return CoachPlan(
                steps = emptyList(),
                totalShifts = 0,
                minClearanceCm = GeometryEngine.computeSensors(startPose, spec, obstacles, 0f).closestCm,
                targetYawDeg = Math.toDegrees(goal.yaw.toDouble()).toFloat(),
                summary = "Already cleanly aligned inside the bay! Shift to P to finish."
            )
        }

        val open = PriorityQueue<Node>(compareBy { it.f })
        val visited = HashMap<Long, Float>(4096)
        val exploredBranches = ArrayList<Pair<List<CarPose>, Boolean>>(64)

        val steerChoices = floatArrayOf(-1f, -0.55f, 0f, 0.55f, 1f)
        val stepLen = 0.72f
        val maxNodes = 2600

        fun heuristic(p: CarPose): Float {
            val d = hypot(p.x - goal.x, p.y - goal.y)
            val yawErr = abs(normalizeAngleRad(p.yaw - goal.yaw))
            return d * 1.15f + yawErr * 2.1f
        }

        val startNode = Node(startPose, 0f, heuristic(startPose), Gear.D, 0f, null, 0f)
        open.add(startNode)

        var bestNode: Node = startNode
        var bestGoalScore = heuristic(startPose)
        var foundGoal: Node? = null
        var expanded = 0

        while (open.isNotEmpty() && expanded < maxNodes) {
            val cur = open.poll() ?: break
            expanded++

            val distToGoal = hypot(cur.pose.x - goal.x, cur.pose.y - goal.y)
            val yawErrRad = abs(normalizeAngleRad(cur.pose.yaw - goal.yaw))
            val curScore = distToGoal + yawErrRad * 1.8f
            if (curScore < bestGoalScore) {
                bestGoalScore = curScore
                bestNode = cur
            }
            if (distToGoal < 0.38f && yawErrRad < Math.toRadians(6.5)) {
                foundGoal = cur
                break
            }

            for (g in arrayOf(Gear.D, Gear.R)) {
                val sign = if (g == Gear.R) -1f else 1f
                for (sr in steerChoices) {
                    val steerDeg = sr * spec.maxSteeringWheelDeg
                    val (_, _, centerRad) = GeometryEngine.ackermannAngles(spec, steerDeg)

                    // Check intermediate sub-steps so thin walls/pillars are never tunneled
                    var p = cur.pose
                    var hit = false
                    val subPts = if (exploredBranches.size < 45) mutableListOf(cur.pose) else null
                    val subCount = 3
                    val ds = (stepLen / subCount) * sign
                    for (k in 1..subCount) {
                        p = GeometryEngine.integrateBicycleStep(p, spec, ds, centerRad)
                        subPts?.add(p)
                        if (GeometryEngine.collidesWithMargin(p, spec, obstacles, marginM = margin)) {
                            hit = true
                            break
                        }
                    }

                    if (hit) {
                        if (subPts != null && exploredBranches.size < 45 && expanded % 7 == 0) {
                            exploredBranches.add(subPts to false)
                        }
                        continue
                    }

                    // Keep within generous arena bounds
                    if (abs(p.x - level.bay.centerX) > 22f || abs(p.y - level.bay.centerY) > 18f) continue

                    val shiftPenalty = if (cur.parent != null && cur.gear != g) 2.25f else 0f
                    val reversePenalty = if (g == Gear.R) 0.14f else 0f
                    val steerChangePenalty = abs(sr - cur.steerRatio) * 0.22f
                    val newG = cur.g + stepLen + shiftPenalty + reversePenalty + steerChangePenalty
                    val key = stateKey(p, g)
                    val prevG = visited[key]
                    if (prevG != null && prevG <= newG) continue
                    visited[key] = newG

                    if (subPts != null && exploredBranches.size < 45 && expanded % 9 == 0) {
                        exploredBranches.add(subPts to true)
                    }

                    val f = newG + heuristic(p)
                    open.add(Node(p, newG, f, g, sr, cur, stepLen))
                }
            }
        }

        val targetNode = foundGoal ?: bestNode
        val isEscape = foundGoal == null && bestGoalScore > 1.4f

        // Reconstruct primitive path
        val chain = mutableListOf<Node>()
        var n: Node? = targetNode
        while (n?.parent != null) {
            chain.add(n)
            n = n.parent
        }
        chain.reverse()

        // If boxed in & no clean path to bay, synthesize a clear escape step ahead/back
        if (chain.isEmpty()) {
            return buildEscapePlan(startPose, spec, level, exploredBranches)
        }

        // Group consecutive same-gear & similar-steer segments into crisp CoachSteps
        val steps = mutableListOf<CoachStep>()
        var minClearance = 300f
        var i = 0
        while (i < chain.size) {
            val g = chain[i].gear
            val sr = chain[i].steerRatio
            var dist = 0f
            val pts = mutableListOf<CarPose>()
            if (i == 0) pts.add(startPose) else pts.add(chain[i - 1].pose)

            while (i < chain.size && chain[i].gear == g && abs(chain[i].steerRatio - sr) < 0.26f) {
                val node = chain[i]
                dist += node.stepDist
                // Sample smooth intermediate points for animation & path line
                val prev = pts.last()
                val (_, _, centerRad) = GeometryEngine.ackermannAngles(spec, node.steerRatio * spec.maxSteeringWheelDeg)
                val sgn = if (g == Gear.R) -1f else 1f
                for (sub in 1..4) {
                    val sp = GeometryEngine.integrateBicycleStep(prev, spec, (node.stepDist / 4f) * sub * sgn, centerRad)
                    pts.add(sp)
                    val sens = GeometryEngine.computeSensors(sp, spec, obstacles, 0f)
                    if (sens.closestCm < minClearance) minClearance = sens.closestCm
                }
                i++
            }

            val steerDeg = sr * spec.maxSteeringWheelDeg
            val (_, _, centerRad) = GeometryEngine.ackermannAngles(spec, steerDeg)
            val radius = GeometryEngine.turnRadius(spec, centerRad)
            val endPose = pts.last()
            val sensAtEnd = GeometryEngine.computeSensors(endPose, spec, obstacles, 0f)
            val (instruction, explanation, mirrorFocus) = describeStep(
                stepIdx = steps.size,
                gear = g,
                steerRatio = sr,
                distanceM = dist,
                bay = level.bay,
                closestCm = sensAtEnd.closestCm,
                hazardName = sensAtEnd.closestHazardName,
                isLast = i >= chain.size
            )

            steps.add(
                CoachStep(
                    index = steps.size + 1,
                    gear = g,
                    targetSteeringDeg = steerDeg,
                    distanceM = dist,
                    endPose = endPose,
                    turnRadiusM = radius,
                    instruction = instruction,
                    explanation = explanation,
                    mirrorFocus = mirrorFocus,
                    waypoints = pts
                )
            )
        }

        // Count gear shifts
        var shifts = 0
        for (k in 1 until steps.size) {
            if (steps[k].gear != steps[k - 1].gear) shifts++
        }

        val summary = if (isEscape) {
            "Tight trap detected — escape & reposition first (${steps.size} steps)."
        } else {
            "Optimal path found: ${steps.size} step${if (steps.size > 1) "s" else ""}, $shifts shift${if (shifts != 1) "s" else ""}, min clearance ${minClearance.toInt()} cm."
        }

        return CoachPlan(
            steps = steps,
            totalShifts = shifts,
            minClearanceCm = minClearance,
            targetYawDeg = Math.toDegrees(goal.yaw.toDouble()).toFloat(),
            isEscapePlan = isEscape,
            summary = summary,
            exploredBranches = exploredBranches
        )
    }

    private fun buildEscapePlan(
        startPose: CarPose,
        spec: VehicleType,
        level: LevelDef,
        explored: List<Pair<List<CarPose>, Boolean>>
    ): CoachPlan {
        val tryDirs = listOf(Pair(Gear.D, 0f), Pair(Gear.R, 0f), Pair(Gear.D, -0.8f), Pair(Gear.R, 0.8f))
        for ((g, sr) in tryDirs) {
            val sgn = if (g == Gear.R) -1f else 1f
            val (_, _, cr) = GeometryEngine.ackermannAngles(spec, sr * spec.maxSteeringWheelDeg)
            val pts = mutableListOf(startPose)
            var ok = true
            var cur = startPose
            for (k in 1..6) {
                cur = GeometryEngine.integrateBicycleStep(cur, spec, 0.25f * sgn, cr)
                if (GeometryEngine.collidesWithMargin(cur, spec, level.obstacles, 0.04f)) {
                    ok = false; break
                }
                pts.add(cur)
            }
            if (ok) {
                return CoachPlan(
                    steps = listOf(
                        CoachStep(
                            index = 1,
                            gear = g,
                            targetSteeringDeg = sr * spec.maxSteeringWheelDeg,
                            distanceM = 1.5f,
                            endPose = pts.last(),
                            turnRadiusM = GeometryEngine.turnRadius(spec, cr),
                            instruction = if (g == Gear.D) "Pull forward to reset" else "Back up slightly to clear",
                            explanation = "You're boxed in tightly right now. Moving straight into open space lets you re-enter cleanly.",
                            mirrorFocus = if (g == Gear.R) "CENTER" else "LEFT",
                            waypoints = pts
                        )
                    ),
                    totalShifts = 0,
                    minClearanceCm = 15f,
                    targetYawDeg = Math.toDegrees(level.bay.targetYaw.toDouble()).toFloat(),
                    isEscapePlan = true,
                    summary = "Cannot enter directly from here — pull out first, then re-analyze.",
                    exploredBranches = explored
                )
            }
        }
        return CoachPlan(
            steps = emptyList(),
            totalShifts = 0,
            minClearanceCm = 0f,
            targetYawDeg = Math.toDegrees(level.bay.targetYaw.toDouble()).toFloat(),
            isEscapePlan = true,
            summary = "Completely blocked! Tap Reset to retry from a clean approach line.",
            exploredBranches = explored
        )
    }

    private fun describeStep(
        stepIdx: Int,
        gear: Gear,
        steerRatio: Float,
        distanceM: Float,
        bay: ParkingBay,
        closestCm: Float,
        hazardName: String,
        isLast: Boolean
    ): Triple<String, String, String> {
        val dirWord = if (gear == Gear.R) "Reverse" else "Drive"
        val steerWord = when {
            steerRatio > 0.7f -> "FULL RIGHT"
            steerRatio > 0.25f -> "HALF RIGHT"
            steerRatio < -0.7f -> "FULL LEFT"
            steerRatio < -0.25f -> "HALF LEFT"
            else -> "STRAIGHT"
        }
        val shortInstr = "$dirWord • $steerWord • ${"%.1f".format(distanceM)} m"
        val mirror = when {
            gear == Gear.R && bay.bayType == BayType.PARALLEL_RIGHT -> if (steerRatio > 0.2f) "RIGHT" else if (steerRatio < -0.2f) "LEFT" else "RIGHT"
            gear == Gear.R && bay.bayType == BayType.PARALLEL_LEFT -> if (steerRatio < -0.2f) "LEFT" else "RIGHT"
            gear == Gear.R -> "CAMERA"
            steerRatio > 0.3f -> "RIGHT"
            steerRatio < -0.3f -> "LEFT"
            else -> "CENTER"
        }
        val reason = when {
            isLast && gear == Gear.D -> "Pull forward to center evenly between obstacles with balanced exit clearance."
            isLast && gear == Gear.R -> "Swing the rear tightly parallel to the curb while watching $hazardName (${closestCm.toInt()} cm)."
            gear == Gear.R && steerRatio > 0.6f -> "Tucks your rear axle toward the right curb first while the nose swings outward — check left mirror!"
            gear == Gear.R && steerRatio < -0.6f -> "Counter-steers your nose inside the bay so the front bumper clears the lead car."
            gear == Gear.D && abs(steerRatio) > 0.5f -> "Shifts your angle forward to widen your turning arc before backing in — nearest hazard: $hazardName (${closestCm.toInt()} cm)."
            stepIdx == 0 && gear == Gear.D -> "Positions your rear axle alongside the bay pivot point before turning in."
            else -> "Keeps your wheels aligned with the bay axis while holding safe clearance (${closestCm.toInt()} cm from $hazardName)."
        }
        return Triple(shortInstr, reason, mirror)
    }

    /** Instant answer to preset or free-text questions from LIVE geometry & telemetry. */
    fun answerQuestion(
        question: String,
        pose: CarPose,
        spec: VehicleType,
        level: LevelDef,
        telemetry: Telemetry,
        plan: CoachPlan?
    ): String {
        val q = question.lowercase()
        val s = telemetry.sensors
        val closestSideLabel = when {
            s.closestSide > 0.25f -> "right"
            s.closestSide < -0.25f -> "left"
            else -> "center"
        }
        val frontBackLabel = if (s.closestIsFront) "front" else "rear"

        return when {
            q.contains("hazard") || q.contains("closest") || q.contains("danger") || q.contains("near") -> {
                if (s.closestCm > 250f) {
                    "You have generous room all around (> 2.5 m). Curb distance is ${s.curbDistanceCm.toInt()} cm."
                } else {
                    "Closest hazard: ${s.closestHazardName} at ${s.closestCm.toInt()} cm near your $frontBackLabel-$closestSideLabel corner. " +
                        if (s.closestCm <= 30f) "STOP or steer away immediately!" else "Creep slowly using the brake."
                }
            }
            q.contains("mirror") || q.contains("look") || q.contains("where") -> {
                when {
                    telemetry.gear == Gear.R && level.bay.curbSide > 0 ->
                        "Watch your RIGHT mirror (dipped toward curb: ${s.curbDistanceCm.toInt()} cm) and sweep to the LEFT mirror for front bumper swing."
                    telemetry.gear == Gear.R && level.bay.curbSide < 0 ->
                        "Focus on your LEFT mirror for the curb (${s.curbDistanceCm.toInt()} cm) and glance at the backup camera lines."
                    telemetry.gear == Gear.R ->
                        "Alternate between the backup camera and both side mirrors to clear ${s.closestHazardName} (${s.closestCm.toInt()} cm)."
                    else ->
                        "Check forward right/left corners against ${s.closestHazardName} (${s.closestCm.toInt()} cm) before pulling deeper."
                }
            }
            q.contains("direct") || q.contains("why not") || q.contains("straight") -> {
                val align = abs(telemetry.alignmentErrorDeg)
                when {
                    s.frontRightCm < 55f ->
                        "Entering directly risks clipping the obstacle on your front-right (${s.frontRightCm.toInt()} cm clearance). Straighten or reverse first to swing the nose clear."
                    align > 18f ->
                        "Your heading is off by ${"%.1f".format(telemetry.alignmentErrorDeg)}°. Pivoting directly now makes the rear axle undercut too early toward the curb."
                    level.bay.length - spec.lengthM < 1.0f ->
                        "This bay only has ${((level.bay.length - spec.lengthM) * 100f).toInt()} cm of spare length! You must use the rear-axle pivot arc tightly."
                    else ->
                        "Pull forward slightly past the bay edge first so your rear axle aligns near the adjacent car's bumper before applying full lock."
                }
            }
            q.contains("shift") || q.contains("fewer") || q.contains("one less") || q.contains("better") -> {
                val shifts = plan?.totalShifts ?: telemetry.shiftCount
                val marginCm = ((level.bay.length - spec.lengthM) * 100f).toInt()
                if (marginCm > 180) {
                    "Yes! With $marginCm cm of spare bay length, a single full-lock reverse and counter-steer finishes in just 1 shift."
                } else {
                    "Current best plan needs $shifts shift${if (shifts != 1) "s" else ""} because spare length is tight ($marginCm cm). Keep wheel fully locked before releasing brake to save shifts."
                }
            }
            q.contains("escape") || q.contains("stuck") || q.contains("out") -> {
                if (s.frontCenterCm > s.rearCenterCm) {
                    "You have more room ahead (${s.frontCenterCm.toInt()} cm vs ${s.rearCenterCm.toInt()} cm rear). Shift D, steer away from the curb, and pull clear."
                } else {
                    "Reverse slowly (${s.rearCenterCm.toInt()} cm rear room) with wheels turned toward the open lane to free your front bumper."
                }
            }
            q.contains("angle") || q.contains("turn") || q.contains("steer") -> {
                val rStr = if (telemetry.turnRadiusM.isInfinite()) "Straight" else "${"%.1f".format(abs(telemetry.turnRadiusM))} m"
                "Wheel: ${telemetry.steeringWheelDeg.toInt()}° | Left Tire: ${"%.1f".format(telemetry.leftWheelDeg)}° | Right Tire: ${"%.1f".format(telemetry.rightWheelDeg)}° | Turn Radius: $rStr | Bay Angle: ${"%.1f".format(telemetry.alignmentErrorDeg)}°."
            }
            else -> {
                val stepHint = plan?.steps?.firstOrNull()?.instruction ?: "Align parallel first, then reverse slowly"
                "Live status: ${s.closestCm.toInt()} cm from ${s.closestHazardName}, ${"%.1f".format(telemetry.alignmentErrorDeg)}° off bay angle, curb ${s.curbDistanceCm.toInt()} cm. Next move: $stepHint."
            }
        }
    }
}
