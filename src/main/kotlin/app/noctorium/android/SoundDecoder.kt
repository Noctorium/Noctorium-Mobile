package app.noctorium.android

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import java.nio.file.Path

/**
 * A sound file as Song Find hears it -- its first twelve seconds at 16 kHz in one channel -- decoded by Android's own
 * decoder. For `AppState.soundDecoder`, so a TikTok sound nobody named can be put to Shazam.
 */
object SoundDecoder {
    private const val SECONDS = 12

    suspend fun decode(file: Path): ShortArray? = withContext(Dispatchers.IO) {
        runCatching { decodeNow(file.toString()) }.getOrNull()
    }

    private fun decodeNow(path: String): ShortArray? {
        val extractor = MediaExtractor().apply { setDataSource(path) }
        try {
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val mono = ArrayList<Float>()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            try {
                while (mono.size < rate * SECONDS) {
                    if (!inputDone) {
                        val at = codec.dequeueInputBuffer(10_000)
                        if (at >= 0) {
                            val read = extractor.readSampleData(codec.getInputBuffer(at)!!, 0)
                            if (read < 0) {
                                codec.queueInputBuffer(at, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(at, 0, read, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val out = codec.dequeueOutputBuffer(info, 10_000)
                    if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else if (out >= 0) {
                        val pcm = codec.getOutputBuffer(out)!!.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frames = info.size / 2 / channels
                        for (frame in 0 until frames) {
                            var sum = 0f
                            for (c in 0 until channels) sum += pcm.get(frame * channels + c)
                            mono.add(sum / channels)
                        }
                        codec.releaseOutputBuffer(out, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            } finally {
                codec.stop()
                codec.release()
            }
            if (mono.isEmpty()) return null
            // Each 16 kHz sample the mean of the samples it covers: low-pass enough for a fingerprint below 5.5 kHz.
            val step = rate / 16_000.0
            return ShortArray((mono.size / step).toInt().coerceAtMost(16_000 * SECONDS)) { i ->
                val from = (i * step).toInt()
                val to = ((i + 1) * step).toInt().coerceIn(from + 1, mono.size)
                (mono.subList(from, to).sum() / (to - from)).toInt().coerceIn(-32768, 32767).toShort()
            }
        } finally {
            extractor.release()
        }
    }
}
