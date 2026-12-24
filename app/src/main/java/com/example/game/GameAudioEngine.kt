package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural real-time offline audio synthesizer for engine RPM harmonics,
 * turbo spool whine, blow-off valve flutter, gunshot exhaust backfires,
 * tire screech, NOS jet roar, horn, collision thud, and parking chimes.
 */
class GameAudioEngine {
    private val sampleRate = 22050
    private var audioTrack: AudioTrack? = null
    @Volatile private var running = false
    private var renderThread: Thread? = null

    @Volatile var enabled: Boolean = true
    @Volatile var engineActive: Boolean = false
    @Volatile var rpm: Float = 950f
    @Volatile var maxRpm: Float = 8500f
    @Volatile var throttle: Float = 0f
    @Volatile var boostPsi: Float = 0f
    @Volatile var slipAmount: Float = 0f
    @Volatile var nosActive: Boolean = false
    @Volatile var hornActive: Boolean = false
    @Volatile var sirenActive: Boolean = false
    @Volatile var backfirePower: Float = 0.8f // 0.3..1.5

    // One-shot trigger counters/timers (in samples)
    @Volatile private var backfireSamplesLeft: Int = 0
    @Volatile private var backfirePeak: Float = 1f
    @Volatile private var bovSamplesLeft: Int = 0
    @Volatile private var impactSamplesLeft: Int = 0
    @Volatile private var impactPeak: Float = 0.8f
    @Volatile private var chimeSamplesLeft: Int = 0
    @Volatile private var checkpointChimeSamplesLeft: Int = 0
    @Volatile private var sensorBeepSamplesLeft: Int = 0
    @Volatile private var sensorBeepFreq: Float = 950f
    @Volatile private var hornBurstSamplesLeft: Int = 0
    @Volatile private var blinkerTickSamplesLeft: Int = 0
    @Volatile private var blinkerTickFreq: Float = 1280f
    @Volatile private var doorSamplesLeft: Int = 0

    fun start() {
        if (running) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return
        }

        audioTrack = track
        running = true
        track.play()

        renderThread = Thread {
            val chunkSize = 512
            val buffer = ShortArray(chunkSize)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var turboPhase = 0.0
            var hornPhase1 = 0.0
            var hornPhase2 = 0.0
            var sirenPhase = 0.0
            var sirenSweep = 0.0
            var chimePos = 0
            var checkpointPos = 0
            var prevNoise = 0f
            var smoothedRpm = 950f
            val twoPi = 2.0 * PI

            while (running) {
                if (!enabled) {
                    buffer.fill(0)
                    try {
                        track.write(buffer, 0, chunkSize)
                        Thread.sleep(16)
                    } catch (_: Exception) {
                        break
                    }
                    continue
                }

                for (i in 0 until chunkSize) {
                    var sample = 0f
                    val targetRpm = rpm.coerceIn(750f, maxRpm + 500f)
                    smoothedRpm += (targetRpm - smoothedRpm) * 0.008f

                    if (engineActive) {
                        // Base cylinder firing frequency (sporty inline-6 / V8 feel)
                        val rpmNorm = (smoothedRpm / maxRpm).coerceIn(0f, 1.15f)
                        val freq = (smoothedRpm / 60f) * 2.4f + 22f
                        phase1 += twoPi * freq / sampleRate
                        phase2 += twoPi * (freq * 1.99f) / sampleRate
                        phase3 += twoPi * (freq * 3.02f) / sampleRate
                        if (phase1 > twoPi) phase1 -= twoPi
                        if (phase2 > twoPi) phase2 -= twoPi
                        if (phase3 > twoPi) phase3 -= twoPi

                        val rawEngine = (
                            sin(phase1).toFloat() * 0.55f +
                                sin(phase2).toFloat() * 0.30f +
                                sin(phase3).toFloat() * 0.18f
                            )
                        val growl = tanh((rawEngine * (1.3f + throttle * 1.6f + rpmNorm * 0.9f)).toDouble()).toFloat()
                        val engineVol = 0.10f + throttle * 0.14f + rpmNorm * 0.08f
                        sample += growl * engineVol

                        // Turbo spool whine
                        if (boostPsi > 0.05f) {
                            val turboFreq = 1200f + boostPsi * 145f
                            turboPhase += twoPi * turboFreq / sampleRate
                            if (turboPhase > twoPi) turboPhase -= twoPi
                            sample += sin(turboPhase).toFloat() * (boostPsi / 24f).coerceIn(0f, 1f) * 0.045f
                        }

                        // Tire screech (band-limited white noise modulated slightly)
                        if (slipAmount > 0.12f) {
                            val n = Random.nextFloat() * 2f - 1f
                            val screech = (n - prevNoise * 0.65f)
                            prevNoise = n
                            val screechVol = ((slipAmount - 0.12f) * 0.14f).coerceAtMost(0.16f)
                            sample += screech * screechVol
                        }

                        // NOS jet roar
                        if (nosActive) {
                            val n = Random.nextFloat() * 2f - 1f
                            val lp = prevNoise * 0.85f + n * 0.15f
                            prevNoise = lp
                            sample += lp * 0.24f
                        }
                    }

                    // Gunshot / Pop & Bang exhaust backfire
                    if (backfireSamplesLeft > 0) {
                        val dur = (sampleRate * 0.16f).toInt()
                        val env = (backfireSamplesLeft.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        val crack = (Random.nextFloat() * 2f - 1f) * env * env
                        val boom = sin(backfireSamplesLeft * 0.045).toFloat() * env
                        sample += (crack * 0.58f + boom * 0.34f) * backfirePeak * backfirePower
                        backfireSamplesLeft--
                    }

                    // Turbo blow-off flutter ("stu-tu-tu")
                    if (bovSamplesLeft > 0) {
                        val total = (sampleRate * 0.34f).toInt()
                        val t = (total - bovSamplesLeft).toFloat() / total.toFloat()
                        val env = (1f - t) * (0.5f + 0.5f * sin(t * 28f))
                        val hiss = (Random.nextFloat() * 2f - 1f) * env * 0.14f
                        sample += hiss
                        bovSamplesLeft--
                    }

                    // Collision thud
                    if (impactSamplesLeft > 0) {
                        val total = (sampleRate * 0.14f).toInt()
                        val env = (impactSamplesLeft.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        val thud = sin(impactSamplesLeft * 0.028).toFloat() * env * 0.45f
                        val crunch = (Random.nextFloat() * 2f - 1f) * env * env * 0.25f
                        sample += (thud + crunch) * impactPeak
                        impactSamplesLeft--
                    }

                    // Dual-tone Turkish air horn (punchy 415Hz + 520Hz with brass overtone)
                    if (hornActive || hornBurstSamplesLeft > 0) {
                        hornPhase1 += twoPi * 415.0 / sampleRate
                        hornPhase2 += twoPi * 520.0 / sampleRate
                        if (hornPhase1 > twoPi) hornPhase1 -= twoPi
                        if (hornPhase2 > twoPi) hornPhase2 -= twoPi
                        val h1 = sin(hornPhase1).toFloat() + sin(hornPhase1 * 2.0).toFloat() * 0.25f
                        val h2 = sin(hornPhase2).toFloat() + sin(hornPhase2 * 2.0).toFloat() * 0.22f
                        sample += tanh(((h1 + h2) * 0.65f).toDouble()).toFloat() * 0.34f
                        if (hornBurstSamplesLeft > 0) hornBurstSamplesLeft--
                    }

                    // Çakar / Polis siren wail (smooth 680Hz - 980Hz oscillation)
                    if (sirenActive) {
                        sirenSweep += twoPi * 1.45 / sampleRate
                        if (sirenSweep > twoPi) sirenSweep -= twoPi
                        val sFreq = 830.0 + sin(sirenSweep) * 165.0
                        sirenPhase += twoPi * sFreq / sampleRate
                        if (sirenPhase > twoPi) sirenPhase -= twoPi
                        val rawSiren = sin(sirenPhase).toFloat() + sin(sirenPhase * 2.0).toFloat() * 0.15f
                        sample += rawSiren * 0.12f
                    }

                    // Authentic hazard / turn-signal electromechanical relay tick-tock
                    if (blinkerTickSamplesLeft > 0) {
                        val total = (sampleRate * 0.024f).toInt()
                        val env = (blinkerTickSamplesLeft.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        sample += sin(blinkerTickSamplesLeft * twoPi * blinkerTickFreq / sampleRate).toFloat() * env * env * 0.14f
                        blinkerTickSamplesLeft--
                    }

                    // Car door open/close metallic latch + low thud
                    if (doorSamplesLeft > 0) {
                        val total = (sampleRate * 0.17f).toInt()
                        val t = (total - doorSamplesLeft).toFloat() / total.toFloat()
                        val env = ((1f - t) * (1f - t)).coerceIn(0f, 1f)
                        val thud = sin(t * twoPi * 95.0).toFloat() * env * 0.36f
                        val latch = if (t < 0.18f) (Random.nextFloat() * 2f - 1f) * 0.22f * (1f - t / 0.18f) else 0f
                        sample += thud + latch
                        doorSamplesLeft--
                    }

                    // Parking sensor beep
                    if (sensorBeepSamplesLeft > 0) {
                        sample += sin(sensorBeepSamplesLeft * twoPi * sensorBeepFreq / sampleRate).toFloat() * 0.08f
                        sensorBeepSamplesLeft--
                    }

                    // Checkpoint pickup double-ding chime
                    if (checkpointChimeSamplesLeft > 0) {
                        val idx = checkpointPos++
                        val f = if (idx < sampleRate / 12) 783.99f else 1174.66f
                        val env = (checkpointChimeSamplesLeft.toFloat() / (sampleRate * 0.28f)).coerceIn(0f, 1f)
                        sample += sin(idx * twoPi * f / sampleRate).toFloat() * env * 0.19f
                        checkpointChimeSamplesLeft--
                        if (checkpointChimeSamplesLeft == 0) checkpointPos = 0
                    }

                    // Victory fanfare chime
                    if (chimeSamplesLeft > 0) {
                        val idx = chimePos++
                        val f = when {
                            idx < sampleRate / 7 -> 523.25f
                            idx < (sampleRate * 2) / 7 -> 659.25f
                            idx < (sampleRate * 3) / 7 -> 783.99f
                            else -> 1046.5f
                        }
                        val env = (chimeSamplesLeft.toFloat() / (sampleRate * 0.9f)).coerceIn(0f, 1f)
                        sample += sin(idx * twoPi * f / sampleRate).toFloat() * env * 0.22f
                        chimeSamplesLeft--
                        if (chimeSamplesLeft == 0) chimePos = 0
                    }

                    val clamped = sample.coerceIn(-0.98f, 0.98f)
                    buffer[i] = (clamped * 32000f).toInt().toShort()
                }

                try {
                    track.write(buffer, 0, chunkSize)
                } catch (_: Exception) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun triggerBackfire(intensity: Float = 1f) {
        backfirePeak = intensity.coerceIn(0.4f, 1.45f)
        backfireSamplesLeft = (sampleRate * (0.11f + Random.nextFloat() * 0.07f)).toInt()
    }

    fun triggerBlowOff() {
        if (bovSamplesLeft < sampleRate / 20) {
            bovSamplesLeft = (sampleRate * 0.34f).toInt()
        }
    }

    fun triggerImpact(strength: Float = 0.7f) {
        impactPeak = strength.coerceIn(0.25f, 1.1f)
        impactSamplesLeft = (sampleRate * 0.14f).toInt()
    }

    fun triggerSensorBeep(highUrgency: Boolean = false) {
        if (sensorBeepSamplesLeft <= 0) {
            sensorBeepFreq = if (highUrgency) 1320f else 880f
            sensorBeepSamplesLeft = (sampleRate * 0.055f).toInt()
        }
    }

    fun triggerHornBurst(durationSec: Float = 0.28f) {
        val target = (sampleRate * durationSec).toInt()
        if (hornBurstSamplesLeft < target) {
            hornBurstSamplesLeft = target
        }
    }

    fun triggerBlinkerTick(isOn: Boolean) {
        blinkerTickFreq = if (isOn) 1380f else 980f
        blinkerTickSamplesLeft = (sampleRate * 0.024f).toInt()
    }

    fun triggerCheckpointChime() {
        checkpointChimeSamplesLeft = (sampleRate * 0.28f).toInt()
    }

    fun triggerDoorSound() {
        doorSamplesLeft = (sampleRate * 0.17f).toInt()
    }

    fun triggerWinChime() {
        chimeSamplesLeft = (sampleRate * 0.9f).toInt()
    }

    fun stop() {
        running = false
        try {
            renderThread?.join(150)
        } catch (_: Exception) {
        }
        renderThread = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }
}
