package com.example.parkcar.engine

import com.example.parkcar.model.CarPose
import com.example.parkcar.model.DrivingControlMode
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.Gear
import com.example.parkcar.model.LevelDef
import com.example.parkcar.model.ReleaseBehavior
import com.example.parkcar.model.SensorReadings
import com.example.parkcar.model.Telemetry
import com.example.parkcar.model.VehicleType
import kotlin.math.abs
import kotlin.math.sign

data class ControlInput(
    val throttle: Float = 0f,        // 0..1
    val brake: Float = 0f,           // 0..1
    val steeringWheelTargetDeg: Float = 0f,
    val isUserSteering: Boolean = false,
    val twoBtnFwdHeld: Boolean = false,
    val twoBtnRevHeld: Boolean = false,
    val twoBtnBrakeHeld: Boolean = false,
    val twoBtnHoldDurationSec: Float = 0f,
    val lastTapFwd: Boolean = true
)

class VehiclePhysics {
    var pose: CarPose = CarPose(0f, 0f, 0f)
        private set
    var speedMs: Float = 0f
        private set
    var steeringWheelDeg: Float = 0f
        private set
    var gear: Gear = Gear.D
        private set
    var shiftCount: Int = 0
        private set
    var hitCount: Int = 0
        private set
    var curbTouchCount: Int = 0
        private set
    var elapsedSec: Float = 0f
        private set
    var twoBtnPower: Float = 0f
        private set
    var steeringHitLockEvent: Boolean = false
        private set
    var lastCollisionEvent: Pair<Float, Boolean>? = null // (speedMs, isCurb)
        private set
    var brakeLightOn: Boolean = false
        private set
    var wheelRotationRad: Float = 0f
        private set

    private var wasHittingObstacle = false
    private var wasTouchingCurb = false
    private var wasAtLock = false
    private var hasStartedMoving = false
    private var lastDrivingGear: Gear = Gear.D
    private var hitCooldownSec = 0f

    fun reset(startPose: CarPose, initialGear: Gear = Gear.D) {
        pose = startPose
        speedMs = 0f
        steeringWheelDeg = 0f
        gear = initialGear
        lastDrivingGear = if (initialGear == Gear.R) Gear.R else Gear.D
        shiftCount = 0
        hitCount = 0
        curbTouchCount = 0
        elapsedSec = 0f
        twoBtnPower = 0f
        wasHittingObstacle = false
        wasTouchingCurb = false
        wasAtLock = false
        hasStartedMoving = false
        hitCooldownSec = 0f
        wheelRotationRad = 0f
        lastCollisionEvent = null
        steeringHitLockEvent = false
    }

    /** Force-set pose & steering during Coach Auto-Demo playback without physics drift. */
    fun setDemoState(newPose: CarPose, newSteerDeg: Float, newGear: Gear, newSpeedMs: Float) {
        pose = newPose
        steeringWheelDeg = newSteerDeg
        gear = newGear
        speedMs = newSpeedMs
        wheelRotationRad += newSpeedMs * 0.016f / 0.34f
    }

    /**
     * Try changing gear with realistic interlock: cannot switch between D and R while moving > 0.45 km/h.
     * Returns true if accepted, false if rejected (play gentle warning feedback).
     */
    fun tryShiftGear(target: Gear): Boolean {
        if (target == gear) return true
        val speedKmh = abs(speedMs * 3.6f)
        val switchingDir = (gear == Gear.D && target == Gear.R) || (gear == Gear.R && target == Gear.D)
        val goingToPark = target == Gear.P && speedKmh > 1.2f
        if ((switchingDir && speedKmh > 0.65f) || goingToPark) {
            return false
        }
        val wasDriveOrRev = gear == Gear.D || gear == Gear.R
        gear = target
        if (target == Gear.D || target == Gear.R) {
            if (hasStartedMoving && wasDriveOrRev) {
                shiftCount++
            } else if (hasStartedMoving && target != lastDrivingGear) {
                shiftCount++
            }
            lastDrivingGear = target
        }
        return true
    }

    fun centerSteering() {
        steeringWheelDeg = 0f
    }

    fun applyDirectSteeringDelta(deltaDeg: Float, spec: VehicleType, deadzoneDeg: Float): Boolean {
        val next = (steeringWheelDeg + deltaDeg).coerceIn(-spec.maxSteeringWheelDeg, spec.maxSteeringWheelDeg)
        val atLock = abs(next) >= spec.maxSteeringWheelDeg - 1.5f
        steeringWheelDeg = if (abs(next) < deadzoneDeg * 0.35f) 0f else next
        val triggered = atLock && !wasAtLock
        wasAtLock = atLock
        if (triggered) steeringHitLockEvent = true
        return triggered
    }

    fun setSteeringWheelAbsolute(deg: Float, spec: VehicleType) {
        val next = deg.coerceIn(-spec.maxSteeringWheelDeg, spec.maxSteeringWheelDeg)
        val atLock = abs(next) >= spec.maxSteeringWheelDeg - 1.5f
        if (atLock && !wasAtLock) steeringHitLockEvent = true
        wasAtLock = atLock
        steeringWheelDeg = next
    }

    fun step(
        dtRaw: Float,
        input: ControlInput,
        level: LevelDef,
        settings: GameSettings
    ): Telemetry {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val spec = settings.vehicleType
        steeringHitLockEvent = false
        lastCollisionEvent = null
        if (hitCooldownSec > 0f) hitCooldownSec -= dt

        // 1. Update steering wheel angle:
        //    - stays put when stationary (real car!)
        //    - self-centers proportionally to wheel travel speed when driver lets go
        if (input.isUserSteering) {
            setSteeringWheelAbsolute(input.steeringWheelTargetDeg, spec)
        } else {
            val speedAbs = abs(speedMs)
            if (speedAbs > 0.06f && abs(steeringWheelDeg) > 0.2f) {
                val returnDegPerSec = (speedAbs * 95f + 22f) * settings.steeringReturnRate
                val step = returnDegPerSec * dt
                steeringWheelDeg = if (abs(steeringWheelDeg) <= step) {
                    0f
                } else {
                    steeringWheelDeg - sign(steeringWheelDeg) * step
                }
            }
            if (abs(steeringWheelDeg) < settings.steeringDeadzoneDeg * 0.2f) {
                steeringWheelDeg = 0f
            }
            wasAtLock = abs(steeringWheelDeg) >= spec.maxSteeringWheelDeg - 1.5f
        }

        // 2. Longitudinal acceleration & braking
        val slopeAccel = -9.81f * level.slopeGrade * kotlin.math.cos(pose.yaw)
        val maxFwdMs = 10.0f / 3.6f // realistic 10 km/h parking speed cap
        val maxRevMs = 7.2f / 3.6f
        val massScale = 1520f / spec.massKg

        if (settings.controlMode == DrivingControlMode.TWO_BUTTON) {
            val fwd = input.twoBtnFwdHeld
            val rev = input.twoBtnRevHeld
            val activeDir = when {
                fwd && !rev -> 1
                rev && !fwd -> -1
                fwd && rev -> if (settings.twoBtnLastTapWins) (if (input.lastTapFwd) 1 else -1) else 0
                else -> 0
            }

            if (input.twoBtnBrakeHeld) {
                // Dedicated brake in two-button mode: firm stop and hold
                val decel = 5.2f * dt
                speedMs = if (abs(speedMs) <= decel) 0f else speedMs - sign(speedMs) * decel
                brakeLightOn = true
                twoBtnPower = 0f
            } else if (activeDir != 0) {
                val targetGear = if (activeDir > 0) Gear.D else Gear.R
                val opposing = (activeDir > 0 && speedMs < -0.15f) || (activeDir < 0 && speedMs > 0.15f)
                if (opposing) {
                    // Decelerate firmly to stop before reversing direction — heavy car feel!
                    val decel = 3.2f * dt
                    speedMs = if (abs(speedMs) <= decel) 0f else speedMs - sign(speedMs) * decel
                    brakeLightOn = true
                    twoBtnPower = 0f
                } else {
                    if (gear != targetGear && abs(speedMs) <= 0.16f) {
                        if (hasStartedMoving && gear != targetGear) shiftCount++
                        gear = targetGear
                        lastDrivingGear = targetGear
                    }
                    val ramp = ((0.38f + input.twoBtnHoldDurationSec * 1.5f) * settings.twoBtnSensitivity)
                        .coerceIn(0.38f, 1.0f)
                    val targetMax = (if (activeDir > 0) settings.twoBtnMaxFwdKmh else settings.twoBtnMaxRevKmh) / 3.6f
                    val targetSpeed = targetMax * ramp * activeDir
                    twoBtnPower = ramp * activeDir
                    val accelRate = 3.6f * massScale * settings.twoBtnSensitivity
                    speedMs += (targetSpeed - speedMs).coerceIn(-accelRate * dt, accelRate * dt)
                    brakeLightOn = false
                }
            } else {
                twoBtnPower = 0f
                brakeLightOn = true
                when (settings.twoBtnRelease) {
                    ReleaseBehavior.INSTANT_STOP -> {
                        if (abs(speedMs) < 0.7f) speedMs = 0f
                        else speedMs -= sign(speedMs) * 4.8f * dt
                    }
                    ReleaseBehavior.FIRM_BRAKE -> {
                        val decel = 3.4f * dt
                        speedMs = if (abs(speedMs) <= decel) 0f else speedMs - sign(speedMs) * decel
                    }
                    ReleaseBehavior.COAST -> {
                        val decel = 1.15f * dt
                        speedMs = if (abs(speedMs) <= decel) 0f else speedMs - sign(speedMs) * decel
                    }
                }
            }
        } else {
            // Classic Automatic Gear Mode (P / R / N / D) with realistic creep
            twoBtnPower = 0f
            brakeLightOn = input.brake > 0.05f || gear == Gear.P
            val throttle = input.throttle.coerceIn(0f, 1f) * settings.throttleSensitivity
            val brake = input.brake.coerceIn(0f, 1f) * settings.brakeSensitivity

            when (gear) {
                Gear.P -> {
                    speedMs = 0f
                }
                Gear.N -> {
                    val accel = slopeAccel - sign(speedMs) * (0.4f + brake * 3.8f)
                    if (abs(speedMs) < 0.03f && abs(slopeAccel) < 0.25f) speedMs = 0f
                    else {
                        val next = speedMs + accel * dt
                        speedMs = if (brake > 0.1f && next * speedMs < 0f) 0f else next
                    }
                }
                Gear.D -> {
                    val creepTarget = (settings.creepFwdSpeedKmh / 3.6f) * (1f - brake).coerceAtLeast(0f)
                    val targetSpeed = if (throttle > 0.02f) {
                        (creepTarget + (maxFwdMs - creepTarget) * throttle).coerceAtMost(maxFwdMs)
                    } else {
                        creepTarget
                    }
                    val force = when {
                        brake > 0.04f -> {
                            val decel = (1.6f + brake * 4.0f)
                            if (speedMs > 0f) -decel else if (speedMs < 0f) decel else 0f
                        }
                        speedMs < targetSpeed -> 2.9f * massScale * (0.55f + throttle * 1.3f)
                        else -> -1.25f
                    }
                    val effectiveSlope = if (settings.hillHoldAssist && abs(speedMs) < 0.08f && brake > 0.02f) 0f else slopeAccel
                    var next = speedMs + (force + effectiveSlope) * dt
                    if (brake > 0.2f && next * speedMs <= 0f) next = 0f
                    if (brake > 0.55f && abs(next) < 0.06f) next = 0f
                    if (throttle < 0.02f && brake < 0.02f && next < 0f && abs(slopeAccel) < 0.45f) next = 0f
                    speedMs = next.coerceIn(-0.9f, maxFwdMs)
                }
                Gear.R -> {
                    val creepTarget = -(settings.creepRevSpeedKmh / 3.6f) * (1f - brake).coerceAtLeast(0f)
                    val targetSpeed = if (throttle > 0.02f) {
                        (creepTarget - (maxRevMs - abs(creepTarget)) * throttle).coerceAtLeast(-maxRevMs)
                    } else {
                        creepTarget
                    }
                    val force = when {
                        brake > 0.04f -> {
                            val decel = (1.6f + brake * 4.0f)
                            if (speedMs < 0f) decel else if (speedMs > 0f) -decel else 0f
                        }
                        speedMs > targetSpeed -> -2.5f * massScale * (0.55f + throttle * 1.25f)
                        else -> 1.25f
                    }
                    val effectiveSlope = if (settings.hillHoldAssist && abs(speedMs) < 0.08f && brake > 0.02f) 0f else slopeAccel
                    var next = speedMs + (force + effectiveSlope) * dt
                    if (brake > 0.2f && next * speedMs <= 0f) next = 0f
                    if (brake > 0.55f && abs(next) < 0.06f) next = 0f
                    if (throttle < 0.02f && brake < 0.02f && next > 0f && abs(slopeAccel) < 0.45f) next = 0f
                    speedMs = next.coerceIn(-maxRevMs, 0.9f)
                }
            }
        }

        if (abs(speedMs) > 0.04f) {
            hasStartedMoving = true
            elapsedSec += dt
        } else if (hasStartedMoving) {
            elapsedSec += dt
        }

        // 3. Exact Ackermann bicycle integration
        val (leftWheelDeg, rightWheelDeg, centerSteerRad) = GeometryEngine.ackermannAngles(spec, steeringWheelDeg)
        val distanceStep = speedMs * dt
        val prevPose = pose
        val candidatePose = GeometryEngine.integrateBicycleStep(pose, spec, distanceStep, centerSteerRad)
        wheelRotationRad += distanceStep / 0.34f

        // 4. Collision & Ultrasonic evaluation
        val sensors = GeometryEngine.computeSensors(candidatePose, spec, level.obstacles, speedMs)
        val colKind = sensors.collisionKind
        if (colKind != null && !colKind.isSoft) {
            if (colKind == com.example.parkcar.model.ObstacleKind.CURB) {
                // Allow gentle slow curb climb feel, or resist at low speed
                if (abs(speedMs) < 0.42f && !sensors.wheelClimbedCurb) {
                    pose = prevPose
                    speedMs *= -0.1f
                } else {
                    pose = candidatePose
                    speedMs *= 0.85f
                }
                if (!wasTouchingCurb && hitCooldownSec <= 0f) {
                    curbTouchCount++
                    lastCollisionEvent = abs(speedMs) to true
                    hitCooldownSec = 0.65f
                }
                wasTouchingCurb = true
            } else {
                // Solid vehicle / wall / pillar / barrier impact — stop cleanly without teleporting
                pose = prevPose
                val impactSpeed = abs(speedMs)
                speedMs = -sign(speedMs) * (impactSpeed * 0.14f).coerceAtMost(0.18f)
                if (!wasHittingObstacle && hitCooldownSec <= 0f && impactSpeed > 0.04f) {
                    hitCount++
                    lastCollisionEvent = impactSpeed to false
                    hitCooldownSec = 0.55f
                }
                wasHittingObstacle = true
            }
        } else {
            pose = candidatePose
            wasHittingObstacle = false
            if (sensors.wheelTouchingCurb && abs(speedMs) > 0.05f && !wasTouchingCurb && hitCooldownSec <= 0f) {
                curbTouchCount++
                lastCollisionEvent = abs(speedMs) to true
                hitCooldownSec = 0.7f
                wasTouchingCurb = true
            } else if (!sensors.wheelTouchingCurb) {
                wasTouchingCurb = false
            }
        }

        val finalSensors = if (pose === candidatePose) sensors
        else GeometryEngine.computeSensors(pose, spec, level.obstacles, speedMs)

        val (alignErrDeg, lonErrCm, inside) = GeometryEngine.bayAlignment(pose, spec, level.bay)
        val latErrCm = GeometryEngine.bayLateralErrorCm(pose, spec, level.bay)
        val turnRadius = GeometryEngine.turnRadius(spec, centerSteerRad)
        val rearSwingDeg = if (speedMs < -0.05f) {
            Math.toDegrees(kotlin.math.atan(0.5 * kotlin.math.tan(centerSteerRad.toDouble()))).toFloat()
        } else 0f

        return Telemetry(
            speedKmh = abs(speedMs * 3.6f),
            speedMs = speedMs,
            steeringWheelDeg = steeringWheelDeg,
            leftWheelDeg = leftWheelDeg,
            rightWheelDeg = rightWheelDeg,
            turnRadiusM = turnRadius,
            alignmentErrorDeg = alignErrDeg,
            centeringLonCm = lonErrCm,
            centeringLatCm = latErrCm,
            insideBay = inside,
            rearSwingDeg = rearSwingDeg,
            sensors = finalSensors,
            shiftCount = shiftCount,
            hitCount = hitCount,
            curbTouchCount = curbTouchCount,
            elapsedSec = elapsedSec,
            twoBtnPower = twoBtnPower,
            gear = gear
        )
    }

    /** Compute honest 1-3 star rating + feedback reasons. */
    fun evaluateResult(level: LevelDef, telemetry: Telemetry, history: List<com.example.parkcar.model.SteeringSample>): com.example.parkcar.model.ParkingResult {
        val absAlign = abs(telemetry.alignmentErrorDeg)
        val absLon = abs(telemetry.centeringLonCm)
        val curbCm = telemetry.sensors.curbDistanceCm
        val reasons = mutableListOf<String>()

        var score = 100
        if (absAlign > 2.0f) {
            val pen = ((absAlign - 2.0f) * 3.5f).toInt().coerceAtMost(25)
            score -= pen
            reasons.add("Alignment off by ${"%.1f".format(absAlign)}°")
        } else {
            reasons.add("Razor-sharp alignment (${"%.1f".format(absAlign)}°)")
        }

        if (level.bay.curbSide != 0 && curbCm > level.maxCurbCmForThreeStars) {
            val pen = ((curbCm - level.maxCurbCmForThreeStars) * 0.8f).toInt().coerceAtMost(22)
            score -= pen
            reasons.add("${curbCm.toInt()} cm from curb (target ≤ ${level.maxCurbCmForThreeStars.toInt()} cm)")
        } else if (level.bay.curbSide != 0) {
            reasons.add("Tight curb tuck (${curbCm.toInt()} cm)")
        }

        if (absLon > 28f) {
            score -= ((absLon - 28f) * 0.35f).toInt().coerceAtMost(15)
            reasons.add("Centering off by ${absLon.toInt()} cm")
        }

        if (telemetry.shiftCount > level.maxShiftsForThreeStars) {
            val extra = telemetry.shiftCount - level.maxShiftsForThreeStars
            score -= (extra * 7).coerceAtMost(21)
            reasons.add("Extra gear shifts: ${telemetry.shiftCount} (target ≤ ${level.maxShiftsForThreeStars})")
        } else {
            reasons.add("Clean maneuver (${telemetry.shiftCount} shifts)")
        }

        if (telemetry.hitCount > 0) {
            score -= telemetry.hitCount * 22
            reasons.add("${telemetry.hitCount} obstacle contact${if (telemetry.hitCount > 1) "s" else ""}")
        }
        if (telemetry.curbTouchCount > 0) {
            score -= telemetry.curbTouchCount * 5
            reasons.add("${telemetry.curbTouchCount} curb rub${if (telemetry.curbTouchCount > 1) "s" else ""}")
        }

        score = score.coerceIn(15, 100)
        val stars = when {
            telemetry.hitCount == 0 && absAlign <= 3.5f && telemetry.shiftCount <= level.maxShiftsForThreeStars &&
                (level.bay.curbSide == 0 || curbCm <= level.maxCurbCmForThreeStars + 4f) -> 3
            score >= 68 && telemetry.hitCount <= 1 -> 2
            else -> 1
        }
        return com.example.parkcar.model.ParkingResult(
            levelId = level.id,
            stars = stars,
            score = score,
            alignmentErrorDeg = telemetry.alignmentErrorDeg,
            curbDistanceCm = curbCm,
            centeringLonCm = telemetry.centeringLonCm,
            shiftCount = telemetry.shiftCount,
            hitCount = telemetry.hitCount,
            curbTouches = telemetry.curbTouchCount,
            elapsedSec = telemetry.elapsedSec,
            reasons = reasons,
            steeringHistory = history
        )
    }
}
