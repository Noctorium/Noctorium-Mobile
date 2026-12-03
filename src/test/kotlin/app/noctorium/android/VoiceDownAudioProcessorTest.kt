package app.noctorium.android

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import app.noctorium.settings.EqualizerSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Voice down as Media3 runs it: what both channels share goes, what differs stays. */
class VoiceDownAudioProcessorTest {
    private fun through(percent: Int, left: Short, right: Short): Pair<Short, Short> {
        val processor = VoiceDownAudioProcessor().apply {
            configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            flush()
            voice = EqualizerSettings(voiceDownPercent = percent).voiceDown
        }
        processor.queueInput(ByteBuffer.allocate(4).order(ByteOrder.nativeOrder()).putShort(left).putShort(right).flip() as ByteBuffer)
        val out = processor.output.order(ByteOrder.nativeOrder())
        return out.short to out.short
    }

    @Test
    fun takesTheMiddleOut() {
        assertEquals(1000.toShort() to 1000.toShort(), through(0, 1000, 1000))
        assertEquals(0.toShort() to 0.toShort(), through(100, 1000, 1000))
        assertEquals(500.toShort() to 500.toShort(), through(50, 1000, 1000))
        // A sound in one ear only keeps half of itself and is heard, upside down, at half in the other.
        assertEquals(500.toShort() to (-500).toShort(), through(100, 1000, 0))
    }

    @Test
    fun passesAnythingButStereoBy() {
        assertFalse(VoiceDownAudioProcessor().configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)) != AudioFormat.NOT_SET)
    }
}
