package com.example.game

import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.Gear
import com.example.data.TransmissionMode
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class ControlInput(
    val throttle: Float = 0f,     // 0..1
    val brake: Float = 0f,        // 0..1
    val steer: Float = 0f,        // -1..1
    val handbrake: Boolean = false,
    val nos: Boolean = false,
    val revBlast: Boolean = false,
    val gear: Gear = Gear.DRIVE,
    val cruiseTargetSpeedPx: Float = 0f,
    val transmissionMode: TransmissionMode = TransmissionMode.AUTOMATIC,
    val manualGearNum: Int = 1
)

data class PlayerCarState(
    var x: Float = 0f,
    var y: Float = 0f,
    var angle: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var angularVel: Float = 0f,
    var wheelAngle: Float = 0f,
    var rpm: Float = 950f,
    var boostPsi: Float = 0f,
    var forwardGearNum: Int = 1,
    var nosAmount: Float = 1f,
    var fuelAmount: Float = 1f,
    var health: Float = 1f,
    var slipAmount: Float = 0f,
    var exhaustHeat: Float = 0f, // 0..1 makes exhaust tips glow cherry-hot!
    var brakingVisual: Boolean = false,
    var reversingVisual: Boolean = false,
    var prevRearLeftX: Float = 0f,
    var prevRearLeftY: Float = 0f,
    var prevRearRightX: Float = 0f,
    var prevRearRightY: Float = 0f,
    var hasPrevTirePos: Boolean = false,
    var prevThrottle: Float = 0f,
    var backfireCooldown: Float = 0f,
    var smokeCooldown: Float = 0f,
    var revBlastTimer: Float = 0f
) {
    val speedPx: Float get() = hypot(vx, vy)
    val speedKmh: Int get() = (speedPx * 0.44f).toInt()
}

data class PlayerFootState(
    var onFoot: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var angle: Float = 0f,
    var walkPhase: Float = 0f,
    var isMoving: Boolean = false,
    var isRunning: Boolean = false
)

data class PhysicsStepEvents(
    val backfireTriggered: Boolean = false,
    val bigBackfire: Boolean = false,
    val blowOffTriggered: Boolean = false,
    val collisionStrength: Float = 0f,
    val hitX: Float = 0f,
    val hitY: Float = 0f,
    val speedTrapPassed: Int = 0,
    val refueled: Boolean = false
)

object PhysicsEngine {

    /** Returns world-space exhaust tip positions and emission angle for the current car setup. */
    fun getExhaustTips(
        car: PlayerCarState,
        spec: CarSpec,
        tuning: CarTuning
    ): List<Triple<Float, Float, Float>> {
        val cosA = cos(car.angle)
        val sinA = sin(car.angle)
        val backAngle = car.angle + PI.toFloat()
        val halfLen = spec.length * 0.5f + 4f
        val halfWid = spec.width * 0.5f

        return if (tuning.exhaustType.sideExit) {
            listOf(
                Triple(
                    car.x + cosA * (-halfLen * 0.35f) - sinA * (halfWid + 3f),
                    car.y + sinA * (-halfLen * 0.35f) + cosA * (halfWid + 3f),
                    car.angle + (PI * 0.72).toFloat()
                ),
                Triple(
                    car.x + cosA * (-halfLen * 0.35f) + sinA * (halfWid + 3f),
                    car.y + sinA * (-halfLen * 0.35f) - cosA * (halfWid + 3f),
                    car.angle - (PI * 0.72).toFloat()
                )
            )
        } else {
            val offsets = when (tuning.exhaustType.tipCount) {
                1 -> listOf(halfWid * 0.48f)
                2 -> listOf(-halfWid * 0.46f, halfWid * 0.46f)
                else -> listOf(-halfWid * 0.58f, -halfWid * 0.32f, halfWid * 0.32f, halfWid * 0.58f)
            }
            offsets.map { lat ->
                val wx = car.x - cosA * halfLen - sinA * lat
                val wy = car.y - sinA * halfLen + cosA * lat
                Triple(wx, wy, backAngle)
            }
        }
    }

    fun stepCar(
        car: PlayerCarState,
        input: ControlInput,
        spec: CarSpec,
        tuning: CarTuning,
        level: LevelDef,
        weather: WeatherMode,
        vfx: VfxEngine,
        dt: Float
    ): PhysicsStepEvents {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        val cosA = cos(car.angle)
        val sinA = sin(car.angle)

        // Decompose velocity into car's forward and right axes
        var vForward = car.vx * cosA + car.vy * sinA
        var vLateral = -car.vx * sinA + car.vy * cosA

        val maxSpeed = spec.effectiveMaxSpeed(tuning.engineLevel, tuning.turboLevel)
        val accelBase = spec.effectiveAccel(tuning.engineLevel, tuning.turboLevel)
        val brakeForce = 390f * (1f + (tuning.brakeLevel - 1) * 0.14f)
        val rainGripPenalty = if (weather == WeatherMode.RAIN) 0.74f else 1f
        val gripTuningBonus = 1f + (tuning.handlingLevel - 1) * 0.08f
        val baseGrip = (spec.baseGrip * gripTuningBonus * rainGripPenalty).coerceIn(0.5f, 1.35f)

        val gear = input.gear
        var nosFiring = false
        var backfireFired = false
        var bigBackfireFired = false
        var bovFired = false

        // Front wheel visual angle smoothly tracks steering
        val targetWheelAngle = input.steer * 0.58f
        car.wheelAngle += (targetWheelAngle - car.wheelAngle) * (clampedDt * 12f).coerceAtMost(1f)

        // Longitudinal force
        var engineThrottle = input.throttle
        when (gear) {
            Gear.PARK -> {
                vForward *= (1f - clampedDt * 11f).coerceAtLeast(0f)
                vLateral *= (1f - clampedDt * 11f).coerceAtLeast(0f)
                if (abs(vForward) < 4f) vForward = 0f
                car.brakingVisual = true
                car.reversingVisual = false
            }
            Gear.NEUTRAL -> {
                if (input.brake > 0f) {
                    val dec = brakeForce * input.brake * clampedDt
                    vForward = if (vForward > 0f) (vForward - dec).coerceAtLeast(0f) else (vForward + dec).coerceAtMost(0f)
                }
                car.brakingVisual = input.brake > 0.05f
                car.reversingVisual = false
            }
            Gear.DRIVE -> {
                val effectiveThrottle = if (input.throttle > 0.05f) {
                    input.throttle
                } else if (input.cruiseTargetSpeedPx > 12f && input.brake < 0.05f && !input.handbrake) {
                    ((input.cruiseTargetSpeedPx - vForward) / 95f).coerceIn(0f, 0.78f)
                } else {
                    0f
                }
                val thrust = accelBase * effectiveThrottle
                vForward += thrust * clampedDt
                if (input.nos && car.nosAmount > 0.02f && input.throttle > 0.1f) {
                    nosFiring = true
                    vForward += (accelBase * 0.92f) * clampedDt
                    val drainRate = 0.24f / (1f + (tuning.nosLevel - 1) * 0.22f)
                    car.nosAmount = (car.nosAmount - drainRate * clampedDt).coerceAtLeast(0f)
                } else {
                    car.nosAmount = (car.nosAmount + 0.035f * clampedDt).coerceAtMost(1f)
                }

                if (input.brake > 0.01f) {
                    if (vForward > 10f) {
                        vForward = (vForward - brakeForce * input.brake * clampedDt).coerceAtLeast(0f)
                    } else {
                        // Gentle brake-to-hold at zero
                        vForward = (vForward - brakeForce * 0.4f * clampedDt).coerceAtLeast(0f)
                    }
                }
                car.brakingVisual = input.brake > 0.05f || input.handbrake
                car.reversingVisual = false
            }
            Gear.REVERSE -> {
                val revSpeedLimit = maxSpeed * 0.34f
                val revThrust = accelBase * 0.58f * input.throttle
                vForward = (vForward - revThrust * clampedDt).coerceAtLeast(-revSpeedLimit)
                if (input.brake > 0.01f) {
                    if (vForward < -5f) {
                        vForward = (vForward + brakeForce * input.brake * clampedDt).coerceAtMost(0f)
                    } else {
                        vForward = (vForward + brakeForce * 0.35f * clampedDt).coerceAtMost(0f)
                    }
                }
                car.brakingVisual = input.brake > 0.05f || input.handbrake
                car.reversingVisual = true
            }
        }

        // Handbrake locks rear tires for juicy drift slides
        if (input.handbrake) {
            vForward *= (1f - clampedDt * 1.45f).coerceAtLeast(0f)
        }

        // Aerodynamic drag & rolling resistance
        val drag = if (nosFiring) 0.36f else 0.48f
        vForward *= (1f - drag * clampedDt).coerceAtLeast(0f)
        if (abs(vForward) < 2.2f && input.throttle < 0.05f) vForward = 0f
        vForward = vForward.coerceIn(-maxSpeed * 0.35f, maxSpeed * (if (nosFiring) 1.24f else 1f))

        // Steering yaw rate (proportional to speed with low-speed maneuverability)
        val absFwd = abs(vForward)
        val speedFactor = (absFwd / 120f).coerceIn(0f, 1f) * (1f - (absFwd / (maxSpeed * 2.1f)).coerceIn(0f, 0.45f))
        val dirSign = if (vForward >= -1f) 1f else -1f
        val driftBoostYaw = if (input.handbrake) 1.42f * spec.baseDriftFactor else 1f
        val targetYaw = input.steer * 2.85f * speedFactor * dirSign * driftBoostYaw
        car.angularVel += (targetYaw - car.angularVel) * (clampedDt * 9.5f).coerceAtMost(1f)
        car.angle += car.angularVel * clampedDt

        // Lateral tire grip (lower when handbraking or high-power drifting -> realistic slide!)
        val driftLateralGrip = when {
            input.handbrake -> 1.35f * baseGrip / spec.baseDriftFactor
            abs(input.steer) > 0.65f && absFwd > 190f -> 3.6f * baseGrip / spec.baseDriftFactor
            else -> 6.8f * baseGrip
        }
        // Slight weight-transfer tail whip during drift
        if (input.handbrake && absFwd > 90f) {
            vLateral -= input.steer * absFwd * 0.032f * spec.baseDriftFactor
        }
        vLateral *= (1f - driftLateralGrip * clampedDt).coerceAtLeast(0f)

        // Convert back to world velocity
        val newCos = cos(car.angle)
        val newSin = sin(car.angle)
        car.vx = vForward * newCos - vLateral * newSin
        car.vy = vForward * newSin + vLateral * newCos

        // Integrate position
        car.x += car.vx * clampedDt
        car.y += car.vy * clampedDt

        // RPM & Automatic Forward Gearbox Simulation
        val speedNorm = (absFwd / maxSpeed).coerceIn(0f, 1.25f)
        val prevGearNum = car.forwardGearNum
        if (input.transmissionMode == TransmissionMode.AUTOMATIC) {
            car.forwardGearNum = when {
                gear != Gear.DRIVE -> 1
                speedNorm < 0.17f -> 1
                speedNorm < 0.34f -> 2
                speedNorm < 0.52f -> 3
                speedNorm < 0.70f -> 4
                speedNorm < 0.88f -> 5
                else -> 6
            }
        } else {
            car.forwardGearNum = if (gear == Gear.DRIVE) input.manualGearNum.coerceIn(1, 6) else 1
        }

        val maxRpm = 8500f
        val gearBaseRatio = (car.forwardGearNum - 1) * 0.16f
        val inGearPos = ((speedNorm - gearBaseRatio) / 0.22f).coerceIn(0f, 1f)
        val desiredRpm = when {
            input.revBlast -> 7900f + sin(car.revBlastTimer * 48f) * 520f
            gear == Gear.PARK || gear == Gear.NEUTRAL -> 950f + input.throttle * 7250f
            nosFiring -> maxRpm * (0.86f + Random.nextFloat() * 0.1f)
            else -> (1100f + inGearPos * 6900f + input.throttle * 900f).coerceIn(900f, maxRpm)
        }
        car.rpm += (desiredRpm - car.rpm) * (clampedDt * 8.5f).coerceAtMost(1f)
        if (input.revBlast) car.revBlastTimer += clampedDt

        // Turbo boost PSI
        val turboMaxPsi = 12f + (tuning.turboLevel - 1) * 4.5f
        val targetPsi = if (input.throttle > 0.35f || nosFiring || input.revBlast) {
            turboMaxPsi * ((car.rpm / maxRpm).coerceIn(0.15f, 1f)) * (if (nosFiring) 1.25f else 1f)
        } else 0f
        car.boostPsi += (targetPsi - car.boostPsi) * (clampedDt * (if (targetPsi > car.boostPsi) 5f else 9f)).coerceAtMost(1f)

        // Fuel consumption (very gentle in Free Roam so players enjoy driving)
        if (input.throttle > 0.1f && level.mode == com.example.data.GameMode.FREE_ROAM) {
            car.fuelAmount = (car.fuelAmount - 0.0045f * clampedDt).coerceAtLeast(0.08f)
        }

        // Slip & Drift VFX calculation
        val slip = if (absFwd > 55f) {
            ((abs(vLateral) / 135f) + if (input.handbrake) 0.45f else 0f).coerceIn(0f, 1.3f)
        } else 0f
        car.slipAmount = slip

        // Tire rear world positions for skid marks & smoke
        val rearOffset = -spec.length * 0.34f
        val sideOffset = spec.width * 0.44f
        val rlX = car.x + newCos * rearOffset - newSin * sideOffset
        val rlY = car.y + newSin * rearOffset + newCos * sideOffset
        val rrX = car.x + newCos * rearOffset + newSin * sideOffset
        val rrY = car.y + newSin * rearOffset - newCos * sideOffset

        if (slip > 0.24f) {
            if (car.hasPrevTirePos) {
                vfx.addSkid(car.prevRearLeftX, car.prevRearLeftY, rlX, rlY, (slip * 0.55f))
                vfx.addSkid(car.prevRearRightX, car.prevRearRightY, rrX, rrY, (slip * 0.55f))
            }
            car.smokeCooldown -= clampedDt
            if (car.smokeCooldown <= 0f) {
                vfx.emitTireSmoke(rlX, rlY, car.vx, car.vy, slip)
                vfx.emitTireSmoke(rrX, rrY, car.vx, car.vy, slip)
                car.smokeCooldown = 0.032f
            }
        }
        car.prevRearLeftX = rlX
        car.prevRearLeftY = rlY
        car.prevRearRightX = rrX
        car.prevRearRightY = rrY
        car.hasPrevTirePos = true

        // Subtle radiator steam puff if car health is low (< 48%)
        if (car.health < 0.48f && Random.nextFloat() < clampedDt * 8f) {
            val hoodX = car.x + newCos * (spec.length * 0.34f)
            val hoodY = car.y + newSin * (spec.length * 0.34f)
            vfx.emitTireSmoke(hoodX, hoodY, car.vx * 0.25f, car.vy * 0.25f, 0.35f)
        }

        // =====================================================
        // EXAGGERATED EXHAUST FLAME & POP-AND-BANG ENGINE
        // =====================================================
        val tips = getExhaustTips(car, spec, tuning)
        val flameScale = tuning.exhaustType.flameScale * (0.58f + tuning.backfireLevel * 0.11f)
        car.backfireCooldown = (car.backfireCooldown - clampedDt).coerceAtLeast(0f)

        val liftedThrottle = car.prevThrottle > 0.45f && input.throttle < 0.2f
        val upshifted = gear == Gear.DRIVE && car.forwardGearNum > prevGearNum && input.throttle > 0.35f

        if (liftedThrottle && car.rpm > 4200f && car.boostPsi > 3.5f) {
            bovFired = true
        }

        if (nosFiring) {
            car.exhaustHeat = (car.exhaustHeat + clampedDt * 2.2f).coerceAtMost(1f)
            tips.forEach { (tx, ty, ta) ->
                vfx.emitContinuousNosFlame(tx, ty, ta, tuning.flamePreset, flameScale * 0.9f)
            }
            if (car.backfireCooldown <= 0f) {
                backfireFired = true
                bigBackfireFired = true
                car.backfireCooldown = 0.28f - tuning.backfireLevel * 0.02f
                tips.forEach { (tx, ty, ta) ->
                    vfx.emitBackfireBurst(tx, ty, ta, tuning.flamePreset, flameScale * 0.88f, bigGunshot = true)
                }
            }
        } else if (input.revBlast) {
            car.exhaustHeat = (car.exhaustHeat + clampedDt * 2.4f).coerceAtMost(1f)
            val interval = (0.24f - tuning.backfireLevel * 0.02f).coerceAtLeast(0.11f)
            if (car.backfireCooldown <= 0f) {
                backfireFired = true
                bigBackfireFired = true
                car.backfireCooldown = interval + Random.nextFloat() * 0.06f
                tips.forEach { (tx, ty, ta) ->
                    vfx.emitBackfireBurst(tx, ty, ta, tuning.flamePreset, flameScale, bigGunshot = true)
                }
            }
        } else if ((upshifted && tuning.backfireLevel >= 2) ||
            (liftedThrottle && car.rpm > (6000f - tuning.backfireLevel * 450f))
        ) {
            if (car.backfireCooldown <= 0f) {
                backfireFired = true
                bigBackfireFired = tuning.backfireLevel >= 4 || upshifted
                car.backfireCooldown = 0.18f
                car.exhaustHeat = (car.exhaustHeat + 0.25f).coerceAtMost(1f)
                tips.forEach { (tx, ty, ta) ->
                    vfx.emitBackfireBurst(tx, ty, ta, tuning.flamePreset, flameScale * 0.85f, bigGunshot = bigBackfireFired)
                }
            }
        } else {
            car.exhaustHeat = (car.exhaustHeat - clampedDt * 0.55f).coerceAtLeast(0f)
        }

        // Extra crackles on overrun deceleration if backfireLevel is high (4 or 5)
        if (!nosFiring && !input.revBlast && tuning.backfireLevel >= 4 &&
            input.throttle < 0.15f && car.rpm > 3500f && car.backfireCooldown <= 0f
        ) {
            if (Random.nextFloat() < (tuning.backfireLevel * 0.09f)) {
                backfireFired = true
                bigBackfireFired = false
                car.backfireCooldown = 0.11f + Random.nextFloat() * 0.11f
                val pick = tips.random()
                vfx.emitBackfireBurst(pick.first, pick.second, pick.third, tuning.flamePreset, flameScale * 0.9f, bigGunshot = false)
            }
        }

        car.prevThrottle = input.throttle

        // =====================================================
        // COLLISION RESOLUTION (Obstacles & AI Traffic)
        // =====================================================
        var collisionStrength = 0f
        var hitX = car.x
        var hitY = car.y
        val carRadius = spec.width * 0.56f

        for (obs in level.obstacles) {
            if (obs.isDynamicCone) {
                val dx = obs.cx - car.x
                val dy = obs.cy - car.y
                val dist = hypot(dx, dy)
                if (dist < carRadius + 10f && dist > 0.01f) {
                    val push = (carRadius + 10f - dist)
                    val nx = dx / dist
                    val ny = dy / dist
                    obs.cx += nx * push * 1.4f
                    obs.cy += ny * push * 1.4f
                    obs.vx += car.vx * 1.2f + nx * 160f
                    obs.vy += car.vy * 1.2f + ny * 160f
                    collisionStrength = maxOf(collisionStrength, 0.25f)
                    hitX = obs.cx
                    hitY = obs.cy
                }
                // Move knocked cone
                obs.cx += obs.vx * clampedDt
                obs.cy += obs.vy * clampedDt
                obs.vx *= (1f - clampedDt * 5f).coerceAtLeast(0f)
                obs.vy *= (1f - clampedDt * 5f).coerceAtLeast(0f)
                continue
            }

            if (obs.type == ObstacleType.LAMP_POST) continue // lamp pole base small visual

            // Transform car center into obstacle's local frame for rotated box collision
            val dx = car.x - obs.cx
            val dy = car.y - obs.cy
            val oCos = cos(-obs.angle)
            val oSin = sin(-obs.angle)
            val localX = dx * oCos - dy * oSin
            val localY = dx * oSin + dy * oCos

            val hw = obs.width * 0.5f
            val hh = obs.height * 0.5f
            val closestX = localX.coerceIn(-hw, hw)
            val closestY = localY.coerceIn(-hh, hh)
            val diffX = localX - closestX
            val diffY = localY - closestY
            val distSq = diffX * diffX + diffY * diffY
            val r = carRadius * 0.96f

            if (distSq < r * r) {
                val dist = kotlin.math.sqrt(distSq).coerceAtLeast(0.001f)
                val overlap = r - dist
                val lnx = if (distSq > 0.001f) diffX / dist else 0f
                val lny = if (distSq > 0.001f) diffY / dist else 1f
                // Rotate normal back to world space
                val wCos = cos(obs.angle)
                val wSin = sin(obs.angle)
                val nx = lnx * wCos - lny * wSin
                val ny = lnx * wSin + lny * wCos

                car.x += nx * overlap
                car.y += ny * overlap
                val vn = car.vx * nx + car.vy * ny
                if (vn < 0f) {
                    val bounce = -vn * 1.32f
                    car.vx += nx * bounce
                    car.vy += ny * bounce
                    car.vx *= 0.68f
                    car.vy *= 0.68f
                    val strength = (abs(vn) / 260f).coerceIn(0.2f, 1.1f)
                    if (strength > collisionStrength) {
                        collisionStrength = strength
                        hitX = car.x - nx * r
                        hitY = car.y - ny * r
                    }
                    car.health = (car.health - strength * 0.045f).coerceAtLeast(0.15f)
                }
            }
        }

        // Traffic car collisions
        for (tc in level.trafficCars) {
            val dx = car.x - tc.x
            val dy = car.y - tc.y
            val dist = hypot(dx, dy)
            val minDist = carRadius + tc.width * 0.56f
            if (dist < minDist && dist > 0.01f) {
                val nx = dx / dist
                val ny = dy / dist
                val overlap = minDist - dist
                car.x += nx * overlap
                car.y += ny * overlap
                val relVn = (car.vx - cos(tc.angle) * tc.speed) * nx + (car.vy - sin(tc.angle) * tc.speed) * ny
                if (relVn < 0f) {
                    car.vx -= nx * relVn * 1.25f
                    car.vy -= ny * relVn * 1.25f
                    tc.speed *= 0.2f
                    val strength = (abs(relVn) / 240f).coerceIn(0.25f, 1.0f)
                    collisionStrength = maxOf(collisionStrength, strength)
                    hitX = (car.x + tc.x) * 0.5f
                    hitY = (car.y + tc.y) * 0.5f
                }
            }
        }

        // Speed traps check
        var trapSpeed = 0
        for (trap in level.speedTraps) {
            if (trap.cooldown > 0f) {
                trap.cooldown -= clampedDt
                continue
            }
            if (abs(car.x - trap.x) < trap.width * 0.5f && abs(car.y - trap.y) < trap.height * 0.5f) {
                if (car.speedKmh >= 65) {
                    trapSpeed = car.speedKmh
                    trap.cooldown = 5f
                }
            }
        }

        // Fuel & Auto-Repair station zone check
        var refueled = false
        for (fz in level.fuelZones) {
            if (hypot(car.x - fz.x, car.y - fz.y) < fz.radius && car.speedKmh < 14) {
                if (car.fuelAmount < 0.99f || car.nosAmount < 0.99f || car.health < 0.99f) {
                    car.fuelAmount = (car.fuelAmount + clampedDt * 0.55f).coerceAtMost(1f)
                    car.nosAmount = (car.nosAmount + clampedDt * 0.85f).coerceAtMost(1f)
                    car.health = (car.health + clampedDt * 0.65f).coerceAtMost(1f)
                    refueled = true
                }
            }
        }

        // Keep strictly inside world bounds
        car.x = car.x.coerceIn(60f, level.worldWidth - 60f)
        car.y = car.y.coerceIn(60f, level.worldHeight - 60f)

        return PhysicsStepEvents(
            backfireTriggered = backfireFired,
            bigBackfire = bigBackfireFired,
            blowOffTriggered = bovFired,
            collisionStrength = collisionStrength,
            hitX = hitX,
            hitY = hitY,
            speedTrapPassed = trapSpeed,
            refueled = refueled
        )
    }

    fun updateTraffic(
        trafficCars: List<TrafficCar>,
        player: PlayerCarState,
        dt: Float,
        sirenOrHighBeam: Boolean = false
    ) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        for (i in trafficCars.indices) {
            val tc = trafficCars[i]
            if (tc.path.isEmpty()) continue
            val wp = tc.path[tc.waypointIdx % tc.path.size]
            val dx = wp.x - tc.x
            val dy = wp.y - tc.y
            val dist = hypot(dx, dy)
            val turnTrigger = when (tc.driverSkill) {
                DriverSkill.GOOD -> 46f
                DriverSkill.NORMAL -> 42f
                DriverSkill.BAD -> 62f // takes wider sloppy corners
            }
            if (dist < turnTrigger) {
                tc.waypointIdx = (tc.waypointIdx + 1) % tc.path.size
            }

            // BAD drivers weave slightly inside their lane; GOOD drivers track cleanly
            tc.swervePhase += clampedDt * (if (tc.driverSkill == DriverSkill.BAD) 2.2f else 0.7f)
            val swayAmt = when (tc.driverSkill) {
                DriverSkill.GOOD -> 0f
                DriverSkill.NORMAL -> sin(tc.swervePhase) * 0.04f
                DriverSkill.BAD -> sin(tc.swervePhase) * 0.24f + cos(tc.swervePhase * 1.9f) * 0.10f
            }

            val desiredAngle = atan2(dy, dx) + swayAmt
            var angleDiff = desiredAngle - tc.angle
            while (angleDiff > PI) angleDiff -= (2 * PI).toFloat()
            while (angleDiff < -PI) angleDiff += (2 * PI).toFloat()
            val steerRate = when (tc.driverSkill) {
                DriverSkill.GOOD -> 5.2f
                DriverSkill.NORMAL -> 4.3f
                DriverSkill.BAD -> 3.4f
            }
            tc.angle += angleDiff * (clampedDt * steerRate).coerceAtMost(1f)

            val fx = cos(tc.angle)
            val fy = sin(tc.angle)

            // Check player proximity ahead
            val pdx = player.x - tc.x
            val pdy = player.y - tc.y
            val pDist = hypot(pdx, pdy)
            val pFwd = pdx * fx + pdy * fy
            val pLat = abs(-pdx * fy + pdy * fx)
            val reactDist = when (tc.driverSkill) {
                DriverSkill.GOOD -> 190f
                DriverSkill.NORMAL -> 145f
                DriverSkill.BAD -> 92f // brakes super late!
            }
            var mustBrake = pDist < reactDist && pFwd > 18f && pLat < (if (tc.driverSkill == DriverSkill.BAD) 36f else 54f)

            // Car-to-car traffic awareness
            if (!mustBrake) {
                for (j in trafficCars.indices) {
                    if (i == j) continue
                    val other = trafficCars[j]
                    val odx = other.x - tc.x
                    val ody = other.y - tc.y
                    val oDist = hypot(odx, ody)
                    val oFwd = odx * fx + ody * fy
                    val oLat = abs(-odx * fy + ody * fx)
                    val followDist = if (tc.driverSkill == DriverSkill.GOOD) 165f else if (tc.driverSkill == DriverSkill.NORMAL) 128f else 82f
                    if (oDist < followDist && oFwd > 16f && oLat < 40f) {
                        mustBrake = true
                        break
                    }
                }
            }

            if (mustBrake && tc.driverSkill == DriverSkill.BAD && tc.speed > 95f) {
                tc.hazardTimer = 1.1f
            } else if (tc.hazardTimer > 0f) {
                tc.hazardTimer = (tc.hazardTimer - clampedDt).coerceAtLeast(0f)
            }

            // Cars yield slightly & flash hazards if player blasts siren/highbeam behind them!
            val pBackDist = hypot(player.x - tc.x, player.y - tc.y)
            if (sirenOrHighBeam && pBackDist < 260f && pFwd < 0f && pLat < 70f) {
                tc.hazardTimer = maxOf(tc.hazardTimer, 0.5f)
            }
            tc.braking = mustBrake
            val speedJitter = if (tc.driverSkill == DriverSkill.BAD) (1f + sin(tc.swervePhase * 0.65f) * 0.18f) else 1f
            val yieldFactor = if (sirenOrHighBeam && pBackDist < 260f && pFwd < 0f && pLat < 70f) 0.55f else 1f
            val targetSpd = if (tc.braking) 0f else (tc.targetSpeed * speedJitter * yieldFactor)
            val accelRate = if (tc.driverSkill == DriverSkill.BAD) (if (tc.braking) 7.5f else 3.2f) else 4.2f
            tc.speed += (targetSpd - tc.speed) * (clampedDt * accelRate).coerceAtMost(1f)
            tc.x += fx * tc.speed * clampedDt
            tc.y += fy * tc.speed * clampedDt
        }
    }

    fun updateNpcs(npcs: List<PedestrianNpc>, player: PlayerCarState, dt: Float, honking: Boolean = false) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        for (npc in npcs) {
            if (npc.path.isNotEmpty()) {
                val wp = npc.path[npc.waypointIdx % npc.path.size]
                val dx = wp.x - npc.x
                val dy = wp.y - npc.y
                val dist = hypot(dx, dy)
                if (dist < 18f) {
                    npc.waypointIdx = (npc.waypointIdx + 1) % npc.path.size
                }
                val desiredAngle = atan2(dy, dx)
                npc.angle = desiredAngle
                val moveSpeed = npc.speed * (if (npc.scaredTimer > 0f) 1.9f else 1f)
                npc.x += cos(desiredAngle) * moveSpeed * clampedDt
                npc.y += sin(desiredAngle) * moveSpeed * clampedDt
                npc.walkPhase += clampedDt * (moveSpeed * 0.2f)
            } else {
                npc.walkPhase += clampedDt * (if (npc.scaredTimer > 0f) 6.5f else 2.5f)
            }

            val pdx = npc.x - player.x
            val pdy = npc.y - player.y
            val pDist = hypot(pdx, pdy)
            if (honking && pDist < 240f && pDist > 0.01f) {
                npc.scaredTimer = 1.6f
                val nx = pdx / pDist
                val ny = pdy / pDist
                npc.x += nx * clampedDt * 58f
                npc.y += ny * clampedDt * 58f
            }
            if (pDist < 72f && pDist > 0.01f) {
                npc.scaredTimer = 1.4f
                val nx = pdx / pDist
                val ny = pdy / pDist
                npc.x += nx * (72f - pDist) * 0.6f
                npc.y += ny * (72f - pDist) * 0.6f
            } else if (npc.scaredTimer > 0f) {
                npc.scaredTimer = (npc.scaredTimer - clampedDt).coerceAtLeast(0f)
            }
        }
    }

    /** Places the walking character right beside the driver's left door. */
    fun spawnPlayerAtDoor(foot: PlayerFootState, car: PlayerCarState, spec: CarSpec) {
        val sideDist = spec.width * 0.5f + 18f
        val doorX = car.x + sin(car.angle) * sideDist
        val doorY = car.y - cos(car.angle) * sideDist
        foot.x = doorX
        foot.y = doorY
        foot.angle = car.angle
        foot.walkPhase = 0f
        foot.isMoving = false
        foot.isRunning = false
        foot.onFoot = true
    }

    /** Updates camera-relative 3D walking/running movement with obstacle & car collision. */
    fun stepPlayerOnFoot(
        foot: PlayerFootState,
        joyX: Float,   // -1..1 (right positive)
        joyY: Float,   // -1..1 (forward positive)
        runHeld: Boolean,
        camYaw: Float,
        car: PlayerCarState,
        spec: CarSpec,
        level: LevelDef,
        dt: Float
    ) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        val mag = hypot(joyX, joyY).coerceIn(0f, 1f)
        if (mag > 0.12f) {
            val fx = cos(camYaw)
            val fz = sin(camYaw)
            val rx = -fz
            val rz = fx
            val dirX = fx * joyY + rx * joyX
            val dirZ = fz * joyY + rz * joyX
            val dirLen = hypot(dirX, dirZ).coerceAtLeast(0.001f)
            val nx = dirX / dirLen
            val nz = dirZ / dirLen
            val speed = if (runHeld) 178f else 108f
            foot.x += nx * speed * mag * clampedDt
            foot.y += nz * speed * mag * clampedDt
            val targetAngle = atan2(nz, nx)
            var diff = targetAngle - foot.angle
            while (diff > PI) diff -= (2 * PI).toFloat()
            while (diff < -PI) diff += (2 * PI).toFloat()
            foot.angle += diff * (clampedDt * 12f).coerceAtMost(1f)
            foot.walkPhase += clampedDt * (if (runHeld) 14f else 9.5f) * mag
            foot.isMoving = true
            foot.isRunning = runHeld
        } else {
            foot.isMoving = false
            foot.isRunning = false
        }

        // Prevent walking through player's own parked car
        val carDx = foot.x - car.x
        val carDy = foot.y - car.y
        val carDist = hypot(carDx, carDy)
        val minCarDist = spec.width * 0.62f + 9f
        if (carDist < minCarDist && carDist > 0.01f) {
            val push = minCarDist - carDist
            foot.x += (carDx / carDist) * push
            foot.y += (carDy / carDist) * push
        }

        // Solid building / wall collision so character walks cleanly on streets
        val footR = 11f
        for (obs in level.obstacles) {
            if (obs.type != ObstacleType.BUILDING && obs.type != ObstacleType.WALL && obs.type != ObstacleType.PARKED_CAR) continue
            val dx = foot.x - obs.cx
            val dy = foot.y - obs.cy
            val oCos = cos(-obs.angle)
            val oSin = sin(-obs.angle)
            val lx = dx * oCos - dy * oSin
            val ly = dx * oSin + dy * oCos
            val hw = obs.width * 0.5f
            val hh = obs.height * 0.5f
            val cx = lx.coerceIn(-hw, hw)
            val cy = ly.coerceIn(-hh, hh)
            val ddx = lx - cx
            val ddy = ly - cy
            val dSq = ddx * ddx + ddy * ddy
            if (dSq < footR * footR && dSq > 0.0001f) {
                val d = kotlin.math.sqrt(dSq)
                val overlap = footR - d
                val wCos = cos(obs.angle)
                val wSin = sin(obs.angle)
                val nx = (ddx / d) * wCos - (ddy / d) * wSin
                val ny = (ddx / d) * wSin + (ddy / d) * wCos
                foot.x += nx * overlap
                foot.y += ny * overlap
            }
        }

        foot.x = foot.x.coerceIn(50f, level.worldWidth - 50f)
        foot.y = foot.y.coerceIn(50f, level.worldHeight - 50f)
    }

    /** Normalized angle difference in degrees (0..180), allowing front-or-back park where appropriate. */
    fun parkingAngleErrorDeg(carAngle: Float, targetAngle: Float): Float {
        var diff = carAngle - targetAngle
        while (diff > PI) diff -= (2 * PI).toFloat()
        while (diff < -PI) diff += (2 * PI).toFloat()
        return Math.toDegrees(abs(diff).toDouble()).toFloat()
    }
}
