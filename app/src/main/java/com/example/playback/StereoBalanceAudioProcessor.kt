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
 * Zero-allocation real-time stereo Left/Right channel balance processor
 * integrated into ExoPlayer's audio sink.
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var balance: Float = 0f

    @Volatile
    private var leftGain: Float = 1f

    @Volatile
    private var rightGain: Float = 1f

    fun setBalance(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        balance = clamped
        val (l, r) = BuiltInEqPresets.computeStereoBalanceGains(clamped)
        leftGain = l
        rightGain = r
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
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

        val output = replaceOutputBuffer(remaining)

        if (abs(balance) < 0.005f) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val lGain = leftGain
        val rGain = rightGain

        while (inputBuffer.remaining() >= 4) {
            val leftSample = inputBuffer.short.toInt()
            val rightSample = inputBuffer.short.toInt()

            val scaledLeft = (leftSample * lGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            val scaledRight = (rightSample * rGain).roundToInt()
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
