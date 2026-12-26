package com.example.parkcar.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.parkcar.model.EnvironmentType
import com.example.parkcar.model.GameSettings
import com.example.parkcar.model.WeatherType
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural real-time audio synthesis (no external audio files needed) + precision haptics.
 * Generates:
 *  - Continuous engine hum modulated by speed, throttle, load, and environment reverb
 *  - Directional stereo ultrasonic parking sensor beeps (front vs rear pitch, L/R pan, cadence)
 *  - Tire scrub noise & rain ambience
 *  - Gear clunk, invalid shift buzz, curb rub, proportional impact thud, victory chime
 */
class SoundAndHaptics(private val context: Context) {

    private val sampleRate = 22050
    @Volatile private var running = false
    private var audioThread: Thread? = null

    @Volatile var speedMs: Float = 0f
    @Volatile var steeringRatio: Float = 0f
    @Volatile var isReverse: Boolean = false
    @Volatile var sensorClosestCm: Float = 300f
    @Volatile var sensorSide: Float = 0f // -1 left, +1 right
    @Volatile var sensorFront: Boolean = true
    @Volatile var env: EnvironmentType = EnvironmentType.RESIDENTIAL
    @Volatile var weather: WeatherType = WeatherType.CLEAR
    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var mutedForPause: Boolean = false

    // One-shot sound triggers
    @Volatile private var eventGearClick = false
    @Volatile private var eventReject = false
    @Volatile private var eventHitIntensity = 0f
    @Volatile private var eventCurbScrape = false
    @Volatile private var eventVictory = false

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun start() {
        if (running) return
        running = true
        audioThread = thread(name = "ParkCarAudio", isDaemon = true) {
            val bufFrames = 512
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufFrames * 4)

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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@thread
            }

            try {
                track.play()
                val pcm = ShortArray(bufFrames * 2)
                val delayLen = (sampleRate * 0.085f).toInt()
                val delayBuf = FloatArray(delayLen)
                var delayIdx = 0

                var enginePhase = 0.0
                var beepPhase = 0.0
                var beepTimer = 0.0
                var beepActiveRemain = 0.0
                var oneShotTimer = 0
                var oneShotKind = 0 // 1 gear, 2 reject, 3 hit, 4 curb, 5 victory
                var oneShotAmp = 0f

                val invSr = 1.0 / sampleRate
                while (running) {
                    val s = settings
                    val masterMute = mutedForPause
                    val speedAbs = abs(speedMs)
                    val engineFreq = 52.0 + speedAbs * 26.0 + (if (isReverse) 6.0 else 0.0)
                    val envReverb = env.reverbAmount
                    val engineVol = if (masterMute) 0f else s.engineVolume * (0.14f + (speedAbs * 0.16f).coerceAtMost(0.28f))
                    val rainVol = if (masterMute || weather != WeatherType.RAIN) 0f else s.ambienceVolume * 0.065f
                    val scrubVol = if (masterMute) 0f else s.ambienceVolume * (abs(steeringRatio) * 0.06f * if (speedAbs > 0.08f) 1f else 0.35f)
                    val sensorVol = if (masterMute) 0f else s.sensorVolume * 0.24f

                    // Trigger one-shots
                    if (eventVictory) { eventVictory = false; oneShotKind = 5; oneShotTimer = (sampleRate * 0.65).toInt(); oneShotAmp = s.alertsVolume * 0.35f }
                    else if (eventHitIntensity > 0f) { oneShotKind = 3; oneShotTimer = (sampleRate * 0.22).toInt(); oneShotAmp = (s.alertsVolume * (0.2f + eventHitIntensity * 0.55f)).coerceAtMost(0.75f); eventHitIntensity = 0f }
                    else if (eventCurbScrape) { eventCurbScrape = false; oneShotKind = 4; oneShotTimer = (sampleRate * 0.18).toInt(); oneShotAmp = s.alertsVolume * 0.28f }
                    else if (eventReject) { eventReject = false; oneShotKind = 2; oneShotTimer = (sampleRate * 0.16).toInt(); oneShotAmp = s.alertsVolume * 0.26f }
                    else if (eventGearClick) { eventGearClick = false; oneShotKind = 1; oneShotTimer = (sampleRate * 0.06).toInt(); oneShotAmp = s.alertsVolume * 0.28f }

                    val distCm = sensorClosestCm
                    val beepFreq = if (sensorFront) 1480.0 else 980.0
                    val periodSec = when {
                        distCm > 155f -> 99.0
                        distCm > 100f -> 0.68
                        distCm > 60f -> 0.38
                        distCm > 30f -> 0.18
                        else -> 0.05 // continuous urgent tone <= 30cm
                    }
                    val panR = ((sensorSide + 1f) * 0.5f).coerceIn(0.15f, 0.85f)
                    val panL = 1f - panR

                    for (i in 0 until bufFrames) {
                        enginePhase += engineFreq * invSr
                        if (enginePhase > 1.0) enginePhase -= 1.0
                        val eng = (sin(enginePhase * 2.0 * PI) * 0.65 + sin(enginePhase * 4.0 * PI) * 0.25 + sin(enginePhase * 6.0 * PI) * 0.10).toFloat() * engineVol

                        // Rain & tire scrub filtered noise
                        val n = (Random.nextFloat() * 2f - 1f)
                        val amb = n * (rainVol + scrubVol)

                        // Ultrasonic sensor beeper
                        var beep = 0f
                        if (distCm <= 155f && sensorVol > 0.01f) {
                            if (distCm <= 25f) {
                                beepPhase += beepFreq * 1.12 * invSr
                                beep = sin(beepPhase * 2.0 * PI).toFloat() * sensorVol * 0.85f
                            } else {
                                beepTimer -= invSr
                                if (beepTimer <= 0.0) {
                                    beepTimer = periodSec
                                    beepActiveRemain = 0.068
                                }
                                if (beepActiveRemain > 0.0) {
                                    beepActiveRemain -= invSr
                                    beepPhase += beepFreq * invSr
                                    beep = sin(beepPhase * 2.0 * PI).toFloat() * sensorVol * (beepActiveRemain / 0.068).toFloat().coerceIn(0f, 1f)
                                }
                            }
                        }

                        // One-shot events
                        var fx = 0f
                        if (oneShotTimer > 0) {
                            oneShotTimer--
                            val t = oneShotTimer.toFloat() / sampleRate
                            fx = when (oneShotKind) {
                                1 -> sin(t * 280.0 * 2 * PI).toFloat() * (t / 0.06f).coerceIn(0f, 1f) * oneShotAmp
                                2 -> sin(t * 210.0 * 2 * PI).toFloat() * (if ((oneShotTimer / 900) % 2 == 0) 1f else 0.2f) * oneShotAmp
                                3 -> (sin(t * 95.0 * 2 * PI).toFloat() * 0.7f + n * 0.5f) * (t / 0.22f).coerceIn(0f, 1f) * oneShotAmp
                                4 -> (n * 0.8f + sin(t * 140.0 * 2 * PI).toFloat() * 0.3f) * (t / 0.18f).coerceIn(0f, 1f) * oneShotAmp
                                5 -> {
                                    val elapsed = 0.65f - t
                                    val f = when {
                                        elapsed < 0.16f -> 523.25
                                        elapsed < 0.32f -> 659.25
                                        else -> 783.99
                                    }
                                    sin(elapsed * f * 2 * PI).toFloat() * (t / 0.65f).coerceIn(0f, 1f) * oneShotAmp
                                }
                                else -> 0f
                            }
                        }

                        // Simple delay reverb tuned by environment (garage / underground echo!)
                        val dry = eng + amb + fx
                        val delayed = delayBuf[delayIdx]
                        delayBuf[delayIdx] = dry + delayed * (envReverb * 0.42f)
                        delayIdx = (delayIdx + 1) % delayLen
                        val mono = dry + delayed * (envReverb * 0.35f)

                        val outL = ((mono + beep * panL) * 32767f).toInt().coerceIn(-32767, 32767)
                        val outR = ((mono + beep * panR) * 32767f).toInt().coerceIn(-32767, 32767)
                        pcm[i * 2] = outL.toShort()
                        pcm[i * 2 + 1] = outR.toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stop() {
        running = false
        audioThread?.interrupt()
        audioThread = null
    }

    fun playGearClick() {
        eventGearClick = true
        vibratePulse(18, 120)
    }

    fun playShiftRejected() {
        eventReject = true
        vibratePattern(longArrayOf(0, 35, 40, 35))
    }

    fun playSteeringLockBump() {
        if (settings.lockHapticEnabled) vibratePulse(22, 160)
    }

    fun playCurbRub() {
        eventCurbScrape = true
        vibratePulse(45, 140)
    }

    fun playImpact(speedMs: Float) {
        val intensity = (speedMs / 1.5f).coerceIn(0.2f, 1.0f)
        eventHitIntensity = intensity
        vibratePulse((40 + intensity * 65).toLong(), (140 + intensity * 110).toInt())
    }

    fun playVictory() {
        eventVictory = true
        vibratePattern(longArrayOf(0, 35, 55, 50, 55, 90))
    }

    fun playMirrorTick() {
        vibratePulse(8, 70)
    }

    private fun vibratePulse(durationMs: Long, amplitude: Int) {
        if (!settings.hapticsEnabled) return
        val scaledAmp = (amplitude * settings.hapticsStrength).toInt().coerceIn(1, 255)
        try {
            val v = vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, scaledAmp))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibratePattern(timings: LongArray) {
        if (!settings.hapticsEnabled) return
        try {
            val v = vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(timings, -1)
            }
        } catch (_: Throwable) {
        }
    }
}
