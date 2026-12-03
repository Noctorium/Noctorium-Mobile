package app.noctorium.android

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import app.noctorium.settings.VoiceDown
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Voice down on the phone: each channel less of what both share, as mpv's pan filter does on the desktop (see
 * [app.noctorium.settings.EqualizerSettings.voiceDown]). Stereo 16-bit and float only; anything else passes by.
 * Always in the path for stereo, so turning it on mid-song is a new number, not a reconfiguration.
 */
@OptIn(UnstableApi::class)
internal class VoiceDownAudioProcessor : BaseAudioProcessor() {
    @Volatile var voice: VoiceDown? = null

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.channelCount == 2 &&
            (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT)
        ) inputAudioFormat else AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size).order(ByteOrder.nativeOrder())
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val now = voice
        if (now == null) {
            out.put(input)
        } else if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (input.remaining() >= 8) {
                val l = input.float
                val r = input.float
                out.putFloat(now.own * l + now.other * r).putFloat(now.own * r + now.other * l)
            }
        } else {
            while (input.remaining() >= 4) {
                val l = input.short.toFloat()
                val r = input.short.toFloat()
                out.putShort(mix(now.own * l + now.other * r)).putShort(mix(now.own * r + now.other * l))
            }
        }
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }

    private fun mix(value: Float): Short = value.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()
}
