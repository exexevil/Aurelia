package com.example.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.BuiltInEqPresets
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Real-time stereo Left/Right channel balance processor integrated directly into ExoPlayer's
 * audio pipeline via DefaultAudioSink.
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var balance: Float = 0f

    fun setBalance(value: Float) {
        balance = value.coerceIn(-1f, 1f)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Process 16-bit stereo PCM; pass-through other formats safely
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount != 2
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val currentBalance = balance
        val output = replaceOutputBuffer(remaining)

        if (abs(currentBalance) < 0.005f) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val (leftGain, rightGain) = BuiltInEqPresets.computeStereoBalanceGains(currentBalance)

        while (inputBuffer.remaining() >= 4) {
            val leftSample = inputBuffer.short.toInt()
            val rightSample = inputBuffer.short.toInt()

            val scaledLeft = (leftSample * leftGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            val scaledRight = (rightSample * rightGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()

            output.putShort(scaledLeft)
            output.putShort(scaledRight)
        }
        while (inputBuffer.hasRemaining()) {
            output.put(inputBuffer.get())
        }
        output.flip()
    }
}
