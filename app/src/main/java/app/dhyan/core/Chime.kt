package app.dhyan.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * A short, original three-note chime for scheduled sessions. Synthesised in
 * memory; no ringtone or bundled audio from another app is used.
 */
object Chime {

    fun play(context: Context) {
        Thread({
            var track: AudioTrack? = null
            try {
                val sampleRate = 44_100
                val seconds = 4.5
                val total = (sampleRate * seconds).toInt()
                val buffer = ShortArray(total)
                val notes = doubleArrayOf(880.0, 1174.66, 1567.98, 1174.66, 1567.98, 2093.0)
                val starts = doubleArrayOf(0.0, 0.42, 0.84, 2.1, 2.52, 2.94)
                val lengths = doubleArrayOf(0.7, 0.7, 1.0, 0.7, 0.7, 1.2)

                for (note in notes.indices) {
                    val start = (starts[note] * sampleRate).toInt()
                    val length = (lengths[note] * sampleRate).toInt()
                    for (i in 0 until length) {
                        val index = start + i
                        if (index >= total) break
                        val t = i.toDouble() / sampleRate
                        val decay = exp(-3.2 * t)
                        val base = sin(2.0 * PI * notes[note] * t) * 0.42 +
                            sin(2.0 * PI * notes[note] * 2.0 * t) * 0.14 +
                            sin(2.0 * PI * notes[note] * 3.0 * t) * 0.06
                        val attack = (t / 0.012).coerceAtMost(1.0)
                        val value = (base * decay * attack * Short.MAX_VALUE * 0.7).toInt()
                        val mixed = buffer[index] + value
                        buffer[index] = mixed.coerceIn(
                            Short.MIN_VALUE.toInt(),
                            Short.MAX_VALUE.toInt(),
                        ).toShort()
                    }
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep((seconds * 1000).toLong())
            } catch (e: Exception) {
                Log.w(TAG, "chime failed", e)
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (e: Exception) {
                    // Already released.
                }
            }
        }, "dhyan-chime").start()
    }

    private const val TAG = "Chime"
}
