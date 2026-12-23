package com.example.game

import com.example.data.FlamePreset
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class ExhaustFlameParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    var size: Float,
    val angle: Float,
    val coreColor: Long,
    val midColor: Long,
    val outerColor: Long,
    val isMachDiamond: Boolean = false
)

data class ShockwaveRing(
    var x: Float,
    var y: Float,
    var radius: Float,
    var maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val colorHex: Long
)

data class SmokeParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    var size: Float,
    val growthRate: Float,
    val isDarkExhaust: Boolean = false
)

data class SparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val colorHex: Long
)

data class SkidMark(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    var alpha: Float
)

data class RainStreak(
    var x: Float,
    var y: Float,
    val len: Float,
    val speed: Float
)

data class FloatingPopup(
    var x: Float,
    var y: Float,
    val text: String,
    val colorHex: Long,
    var life: Float,
    val maxLife: Float
)

/**
 * High-impact VFX manager handling exaggerated multi-layered exhaust flames,
 * Mach shock diamonds, shockwave rings, ember sparks, tire smoke, persistent
 * skid marks, collision sparks, rain streaks, world popups, and screen shake.
 */
class VfxEngine {
    val flames = ArrayList<ExhaustFlameParticle>(240)
    val shockwaves = ArrayList<ShockwaveRing>(32)
    val smoke = ArrayList<SmokeParticle>(280)
    val sparks = ArrayList<SparkParticle>(180)
    val skids = ArrayList<SkidMark>(450)
    val popups = ArrayList<FloatingPopup>(24)
    val rain = ArrayList<RainStreak>(90)

    var shakeTrauma: Float = 0f
    var exhaustFlashIntensity: Float = 0f
    var exhaustFlashX: Float = 0f
    var exhaustFlashY: Float = 0f
    var exhaustFlashColor: Long = 0xFFFF6D00

    init {
        repeat(90) {
            rain += RainStreak(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                len = 22f + Random.nextFloat() * 30f,
                speed = 1.6f + Random.nextFloat() * 0.9f
            )
        }
    }

    fun clear() {
        flames.clear()
        shockwaves.clear()
        smoke.clear()
        sparks.clear()
        skids.clear()
        popups.clear()
        shakeTrauma = 0f
        exhaustFlashIntensity = 0f
    }

    fun emitBackfireBurst(
        x: Float,
        y: Float,
        dirAngle: Float,
        preset: FlamePreset,
        scale: Float,
        bigGunshot: Boolean = false
    ) {
        val count = if (bigGunshot) 11 else 6
        val speedBase = (if (bigGunshot) 340f else 220f) * (0.85f + scale * 0.25f)

        exhaustFlashX = x
        exhaustFlashY = y
        exhaustFlashColor = preset.glowHex
        exhaustFlashIntensity = (if (bigGunshot) 1.35f else 0.85f).coerceAtMost(1.6f)
        if (bigGunshot) {
            shakeTrauma = (shakeTrauma + 0.36f * scale.coerceAtMost(1.6f)).coerceAtMost(1.1f)
        } else {
            shakeTrauma = (shakeTrauma + 0.14f).coerceAtMost(0.8f)
        }

        // Expanding glowing shockwave ring on gunshot pop
        if (bigGunshot || Random.nextFloat() < 0.65f) {
            shockwaves += ShockwaveRing(
                x = x + cos(dirAngle) * 14f,
                y = y + sin(dirAngle) * 14f,
                radius = 5f,
                maxRadius = (if (bigGunshot) 64f else 38f) * scale.coerceAtLeast(0.8f),
                life = 0.26f,
                maxLife = 0.26f,
                colorHex = preset.glowHex
            )
        }

        // Layered flame tongues & Mach shock diamonds
        repeat(count) { i ->
            val spread = (Random.nextFloat() - 0.5f) * 0.32f
            val a = dirAngle + spread
            val spd = speedBase * (0.55f + Random.nextFloat() * 0.85f)
            val life = (if (bigGunshot) 0.26f else 0.17f) + Random.nextFloat() * 0.10f
            flames += ExhaustFlameParticle(
                x = x + cos(a) * (4f + i * 2.2f),
                y = y + sin(a) * (4f + i * 2.2f),
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                life = life,
                maxLife = life,
                size = (11f + Random.nextFloat() * 11f) * scale,
                angle = a,
                coreColor = preset.coreHex,
                midColor = preset.midHex,
                outerColor = preset.outerHex,
                isMachDiamond = i % 3 == 0 && scale >= 1.15f
            )
        }

        // Glowing hot embers shooting out
        val emberCount = if (bigGunshot) 10 else 4
        repeat(emberCount) {
            val spread = (Random.nextFloat() - 0.5f) * 0.65f
            val a = dirAngle + spread
            val spd = 280f + Random.nextFloat() * 300f * scale
            sparks += SparkParticle(
                x = x,
                y = y,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                life = 0.28f + Random.nextFloat() * 0.28f,
                maxLife = 0.56f,
                colorHex = if (Random.nextBoolean()) preset.midHex else 0xFFFFF59D
            )
        }

        // Dark soot puff accompanying bang
        if (smoke.size < 270) {
            smoke += SmokeParticle(
                x = x + cos(dirAngle) * 18f,
                y = y + sin(dirAngle) * 18f,
                vx = cos(dirAngle) * 75f + (Random.nextFloat() - 0.5f) * 35f,
                vy = sin(dirAngle) * 75f + (Random.nextFloat() - 0.5f) * 35f,
                life = 0.6f,
                maxLife = 0.6f,
                size = 10f * scale.coerceAtLeast(0.8f),
                growthRate = 38f,
                isDarkExhaust = true
            )
        }
    }

    fun emitContinuousNosFlame(
        x: Float,
        y: Float,
        dirAngle: Float,
        preset: FlamePreset,
        scale: Float
    ) {
        exhaustFlashX = x
        exhaustFlashY = y
        exhaustFlashColor = preset.glowHex
        exhaustFlashIntensity = 1.0f.coerceAtLeast(exhaustFlashIntensity)
        val a = dirAngle + (Random.nextFloat() - 0.5f) * 0.14f
        val spd = (360f + Random.nextFloat() * 140f) * (0.85f + scale * 0.25f)
        if (flames.size < 230) {
            flames += ExhaustFlameParticle(
                x = x,
                y = y,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                life = 0.16f,
                maxLife = 0.16f,
                size = (13f + Random.nextFloat() * 8f) * scale,
                angle = a,
                coreColor = preset.coreHex,
                midColor = preset.midHex,
                outerColor = preset.outerHex,
                isMachDiamond = true
            )
        }
    }

    fun emitTireSmoke(x: Float, y: Float, vx: Float, vy: Float, intensity: Float = 1f) {
        if (smoke.size >= 275) smoke.removeAt(0)
        smoke += SmokeParticle(
            x = x + (Random.nextFloat() - 0.5f) * 8f,
            y = y + (Random.nextFloat() - 0.5f) * 8f,
            vx = vx * 0.12f + (Random.nextFloat() - 0.5f) * 32f,
            vy = vy * 0.12f + (Random.nextFloat() - 0.5f) * 32f,
            life = 0.85f + Random.nextFloat() * 0.45f,
            maxLife = 1.3f,
            size = 7f + intensity * 6f,
            growthRate = 28f + intensity * 14f,
            isDarkExhaust = false
        )
    }

    fun emitCollisionSparks(x: Float, y: Float, strength: Float) {
        val count = (10 + (strength * 14).toInt()).coerceAtMost(28)
        shakeTrauma = (shakeTrauma + 0.45f * strength.coerceAtMost(1.2f)).coerceAtMost(1.2f)
        repeat(count) {
            val a = Random.nextFloat() * (Math.PI * 2).toFloat()
            val spd = 120f + Random.nextFloat() * 260f * strength
            if (sparks.size < 180) {
                sparks += SparkParticle(
                    x = x,
                    y = y,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    life = 0.25f + Random.nextFloat() * 0.25f,
                    maxLife = 0.5f,
                    colorHex = if (Random.nextFloat() < 0.5f) 0xFFFFFFFF else 0xFFFFAB00
                )
            }
        }
    }

    fun addSkid(x1: Float, y1: Float, x2: Float, y2: Float, alpha: Float = 0.52f) {
        if (skids.size >= 440) {
            skids.removeAt(0)
        }
        skids += SkidMark(x1, y1, x2, y2, alpha.coerceIn(0.15f, 0.7f))
    }

    fun addPopup(x: Float, y: Float, text: String, colorHex: Long) {
        if (popups.size > 16) popups.removeAt(0)
        popups += FloatingPopup(
            x = x,
            y = y,
            text = text,
            colorHex = colorHex,
            life = 1.15f,
            maxLife = 1.15f
        )
    }

    fun update(dt: Float, isRaining: Boolean) {
        shakeTrauma = (shakeTrauma - dt * 2.4f).coerceAtLeast(0f)
        exhaustFlashIntensity = (exhaustFlashIntensity - dt * 5.2f).coerceAtLeast(0f)

        val fi = flames.iterator()
        while (fi.hasNext()) {
            val f = fi.next()
            f.life -= dt
            if (f.life <= 0f) {
                fi.remove()
            } else {
                f.x += f.vx * dt
                f.y += f.vy * dt
                f.vx *= (1f - dt * 4.5f)
                f.vy *= (1f - dt * 4.5f)
                f.size *= (1f - dt * 2.2f).coerceAtLeast(0.4f)
            }
        }

        val rgi = shockwaves.iterator()
        while (rgi.hasNext()) {
            val r = rgi.next()
            r.life -= dt
            if (r.life <= 0f) {
                rgi.remove()
            } else {
                val t = 1f - (r.life / r.maxLife)
                r.radius = r.maxRadius * t
            }
        }

        val si = smoke.iterator()
        while (si.hasNext()) {
            val s = si.next()
            s.life -= dt
            if (s.life <= 0f) {
                si.remove()
            } else {
                s.x += s.vx * dt
                s.y += s.vy * dt
                s.vx *= (1f - dt * 1.9f)
                s.vy *= (1f - dt * 1.9f)
                s.size += s.growthRate * dt
            }
        }

        val spi = sparks.iterator()
        while (spi.hasNext()) {
            val p = spi.next()
            p.life -= dt
            if (p.life <= 0f) {
                spi.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= (1f - dt * 2.5f)
                p.vy *= (1f - dt * 2.5f)
            }
        }

        val pi = popups.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life -= dt
            if (p.life <= 0f) pi.remove() else p.y -= 42f * dt
        }

        // Gently fade oldest skids when buffer is busy
        if (skids.size > 320) {
            for (k in 0 until 40) {
                skids[k].alpha -= dt * 0.08f
            }
            skids.removeAll { it.alpha <= 0.04f }
        }

        if (isRaining) {
            for (d in rain) {
                d.y += d.speed * dt
                d.x -= d.speed * 0.22f * dt
                if (d.y > 1.08f) {
                    d.y = -0.08f
                    d.x = Random.nextFloat() * 1.2f
                }
                if (d.x < -0.1f) d.x = 1.15f
            }
        }
    }
}
