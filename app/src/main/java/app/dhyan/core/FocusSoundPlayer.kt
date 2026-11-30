package app.dhyan.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.PowerManager
import android.util.Log
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original, procedurally generated focus soundscapes. Nothing is bundled from
 * another product: brown noise, filtered rain and a slow sine drone are
 * synthesised on the device while a focus phase is running.
 */
class FocusSoundPlayer(private val context: Context) {

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager

    private var track: AudioTrack? = null
    private var thread: Thread? = null
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile private var running = false
    @Volatile private var fadeOut = false
    private var current: FocusSound = FocusSound.OFF

    fun sync(state: FocusState, sound: FocusSound, volume: Float) {
        val shouldPlay = state.running && !state.paused && !state.isBreak && sound != FocusSound.OFF
        if (!shouldPlay) {
            stop()
            return
        }
        if (running && current == sound) {
            track?.setVolume(volume.coerceIn(0f, 1f))
            return
        }
        start(sound, volume)
    }

    @Synchronized
    private fun start(sound: FocusSound, volume: Float) {
        stop()
        current = sound

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    stop()
                }
            }
            .build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Log.i(TAG, "audio focus denied")
            return
        }
        focusRequest = request

        val sampleRate = 44_100
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8_192)

        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.w(TAG, "could not create audio track", e)
            releaseFocus()
            return
        }

        track = t
        t.setVolume(volume.coerceIn(0f, 1f))
        t.play()

        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dhyan:focus-sound").apply {
            setReferenceCounted(false)
            acquire(3 * 60 * 60 * 1000L)
        }

        running = true
        fadeOut = false
        thread = Thread({ render(t, sound, sampleRate) }, "dhyan-focus-sound").apply {
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun render(track: AudioTrack, sound: FocusSound, sampleRate: Int) {
        val buffer = ShortArray(2_048)
        val random = Random(System.nanoTime())
        var brown = 0.0
        var rain = 0.0
        var droplet = 0.0
        var dropletPhase = 0.0
        var n = 0L
        var fade = 1.0

        while (running) {
            for (i in buffer.indices) {
                val time = n.toDouble() / sampleRate
                val white = random.nextDouble(-1.0, 1.0)
                val sample = when (sound) {
                    FocusSound.BROWN -> {
                        brown = (brown + 0.02 * white).coerceIn(-1.0, 1.0)
                        brown * 0.9
                    }

                    FocusSound.RAIN -> {
                        rain = 0.985 * rain + 0.015 * white
                        val hiss = white - rain
                        var out = (rain * 0.8 + hiss * 0.22) * 0.9
                        if (random.nextDouble() < 0.00035) {
                            droplet = 1.0
                            dropletPhase = 0.0
                        }
                        if (droplet > 0.001) {
                            out += sin(dropletPhase * 2.0 * PI) * droplet * 0.12
                            dropletPhase += 1_600.0 / sampleRate
                            droplet *= 0.995
                        }
                        out
                    }

                    FocusSound.DRONE -> {
                        val lfo = 0.72 + 0.28 * sin(2.0 * PI * 0.045 * time)
                        (sin(2.0 * PI * 110.0 * time) * 0.28 +
                            sin(2.0 * PI * 164.81 * time) * 0.18 +
                            sin(2.0 * PI * 220.0 * time) * 0.10 +
                            sin(2.0 * PI * 329.63 * time) * 0.05) * lfo
                    }

                    FocusSound.OFF -> 0.0
                }
                if (fadeOut) fade *= 0.99985
                val value = (sample * fade * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[i] = value.toShort()
                n++
            }
            val written = try {
                track.write(buffer, 0, buffer.size)
            } catch (e: Exception) {
                break
            }
            if (written <= 0) break
            if (fadeOut && fade < 0.02) break
        }
    }

    @Synchronized
    fun stop() {
        if (!running && track == null) return
        fadeOut = true
        running = false
        val t = thread
        thread = null
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(400)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        try {
            track?.pause()
            track?.flush()
            track?.release()
        } catch (e: Exception) {
            // Already released.
        }
        track = null
        current = FocusSound.OFF
        releaseFocus()
        try {
            wakeLock?.release()
        } catch (e: Exception) {
            // Not held.
        }
        wakeLock = null
    }

    private fun releaseFocus() {
        val request = focusRequest ?: return
        try {
            audio.abandonAudioFocusRequest(request)
        } catch (e: Exception) {
            // Ignore.
        }
        focusRequest = null
    }

    companion object {
        private const val TAG = "FocusSound"
    }
}
