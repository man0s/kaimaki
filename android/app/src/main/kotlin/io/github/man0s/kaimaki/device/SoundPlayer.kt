package io.github.man0s.kaimaki.device

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.VolumeShaper
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import java.io.IOException
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** A real machine, a frother and a soft bell. All are played from memory, so they start at once and loop without a gap. */
class SoundPlayer(context: Context) {
    private val assets = context.assets
    private val worker by lazy { Handler(HandlerThread("Sounds").apply { start() }.looper) }
    private var tape: ShortArray? = null
    private var whisk: ShortArray? = null
    private var machine: AudioTrack? = null
    private var frother: AudioTrack? = null

    private fun track(samples: ShortArray, from: Int = 0, count: Int = samples.size - from) = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(
                AudioAttributes.USAGE_MEDIA
            ).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        )
        .setAudioFormat(
            AudioFormat.Builder().setEncoding(
                AudioFormat.ENCODING_PCM_16BIT
            ).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        )
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(count * 2).build()
        .apply { write(samples, from, count) }
    private fun frame(seconds: Double) = (seconds * RATE).toInt()

    /** The machine runs until [stopMachine]. @param pre Seconds during which it only wets the coffee, more quietly */
    fun startMachine(pre: Float) = attempt { runMachine(pre) }
    fun stopMachine() = attempt(::switchOff)

    /** Phones fail at sound in many ways. None of them is worth stopping a shot for. */
    private fun attempt(work: () -> Unit) {
        worker.post {
            try {
                work()
            } catch (e: IOException) {
                Log.w(TAG, "No sound", e)
            } catch (e: RuntimeException) {
                Log.w(TAG, "No sound", e)
            }
        }
    }
    private fun runMachine(pre: Float) {
        halt()
        val samples = tape ?: decode("machine.m4a").also { tape = it }
        machine = track(samples).apply {
            setLoopPoints(frame(LOOP), frame(LOOP_END), -1)
            if (pre > 0) {
                setVolume(0.25f)
                worker.postDelayed({ if (machine === this) setVolume(0.5f) }, (pre * 1000).toLong())
            } else {
                setVolume(0.5f)
            }
            play()
        }
    }
    private fun switchOff() {
        if (machine == null) return
        halt()
        val samples = tape ?: return
        play(track(samples, frame(OFF)), samples.size - frame(OFF), 0.5f)
    }

    /** The frother runs until [stopFrother]. @param ice There are cubes in the cup */
    fun startFrother(ice: Boolean) = attempt {
        stopWhisk()
        val samples = whisk ?: decode("frother.m4a").also { whisk = it }
        frother = track(samples, frame(if (ice) FROTHER_ICE else FROTHER_PLAIN), frame(FROTHER_LENGTH)).apply {
            setLoopPoints(0, frame(FROTHER_LENGTH), -1)
            setVolume(0.7f)
            fade(this, 200, 0f, 1f)
            play()
        }
    }
    fun stopFrother() = attempt(::stopWhisk)
    private fun stopWhisk() {
        val track = frother ?: return
        frother = null
        fadeOut(track, 250)
    }

    private fun halt() {
        val track = machine ?: return
        machine = null
        fadeOut(track, 60)
    }

    /** Cutting a wave in the middle clicks. */
    private fun fadeOut(track: AudioTrack, millis: Long) {
        worker.postDelayed(track::release, millis + 60)
        fade(track, millis, 1f, 0f)
    }
    private fun fade(track: AudioTrack, millis: Long, from: Float, to: Float) = track.createVolumeShaper(
        VolumeShaper.Configuration.Builder().setDuration(millis).setCurve(floatArrayOf(0f, 1f), floatArrayOf(from, to)).build()
    ).apply(VolumeShaper.Operation.PLAY)
    private fun play(track: AudioTrack, frames: Int, volume: Float) {
        track.setVolume(volume)
        track.play()
        worker.postDelayed(track::release, frames * 1000L / RATE + 300)
    }

    /** Soft bell notes, for when both hands are busy. */
    fun chime(notes: Int) = attempt {
        val samples = ShortArray(frame(notes * 0.24 + 0.75))
        for (note in 0 until notes) {
            for ((pitch, loud) in listOf(880.0 to 0.3, 1760.0 to 0.09)) {
                val from = frame(note * 0.24)
                val step = 2 * PI * pitch * (if (note > 0) 1.26 else 1.0) / RATE
                for (i in 0 until frame(0.75)) {
                    val t = i.toDouble() / RATE
                    val volume = loud * min(1.0, t / 0.01) * exp(-t * 7.6)
                    samples[from + i] =
                        (samples[from + i] + sin(step * i) * volume * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                }
            }
        }
        play(track(samples), samples.size, 1f)
    }

    @SuppressLint("InlinedApi") // the name of a key, which older phones just do not have
    private fun decode(name: String): ShortArray {
        val extractor = MediaExtractor()
        assets.openFd(name).use { extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        extractor.selectTrack(0)
        val format = extractor.getTrackFormat(0)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        val out = ShortArray(RATE * 21)
        var size = 0
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (true) {
                if (!fed) {
                    codec.dequeueInputBuffer(5_000).takeIf { it >= 0 }?.let { index ->
                        val read = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            fed = true
                        } else {
                            codec.queueInputBuffer(index, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val index = codec.dequeueOutputBuffer(info, 5_000)
                if (index >= 0) {
                    val buffer = codec.getOutputBuffer(index)!!.asShortBuffer()
                    val count = min(info.size / 2, out.size - size)
                    buffer.get(out, size, count)
                    size += count
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            codec.release()
            extractor.release()
        }
        // Some decoders leave in the silence that the encoder puts at the start. The loop has to fit to the sample.
        val delay = if (format.containsKey(MediaFormat.KEY_ENCODER_DELAY)) format.getInteger(MediaFormat.KEY_ENCODER_DELAY) else 2112
        val skip = if (size > 866_000) delay else 0
        Log.d(TAG, "$name: $size frames, skipping $skip")
        return out.copyOfRange(skip, size)
    }

    private companion object {
        const val TAG = "Sounds"
        const val RATE = 44_100

        // The recording: the start, a steady part that can go on for ever, and the switch at the end. In seconds.
        const val LOOP = 14.04
        const val LOOP_END = 17.973
        const val OFF = 18.013

        // Two loops, with ice and without. Each goes on for a moment on both sides,
        // so it does not matter if a decoder moves everything a little. In seconds.
        const val FROTHER_ICE = 0.06
        const val FROTHER_PLAIN = 4.18
        const val FROTHER_LENGTH = 4.0
    }
}
