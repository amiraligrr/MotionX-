package ir.amiraligrr.motionx.engine.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Applies per-clip gain to decoded 16-bit PCM. Transformer's audio pipeline supplies
 * 16-bit PCM; formats that cannot be gained safely are passed through unchanged.
 */
class GainAudioProcessor(private val gain: Float) : BaseAudioProcessor() {

    private val safeGain = gain.coerceIn(0f, 4f)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            inputAudioFormat
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val output = replaceOutputBuffer(remaining)
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || safeGain == 1f) {
            output.put(inputBuffer)
        } else {
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.short.toInt()
                val scaled = (sample * safeGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                output.putShort(scaled.toShort())
            }
            if (inputBuffer.hasRemaining()) output.put(inputBuffer)
        }
        output.flip()
    }
}
