package com.sonicflow.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

class ChannelBalanceProcessor : BaseAudioProcessor() {
    @Volatile
    private var balance = 0f

    fun setBalance(value: Float) {
        require(value.isFinite() && value in MIN_BALANCE..MAX_BALANCE) {
            "Channel balance must be between -1.0 and 1.0."
        }
        balance = value
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.channelCount == 2 &&
            inputAudioFormat.encoding in setOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT)
        ) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val encoding = inputAudioFormat.encoding
        val leftGain = if (balance > 0f) 1f - balance else 1f
        val rightGain = if (balance < 0f) 1f + balance else 1f
        val bytesPerSample = if (encoding == C.ENCODING_PCM_16BIT) 2 else Float.SIZE_BYTES
        require(inputBuffer.remaining() % (bytesPerSample * 2) == 0) {
            "The decoded stereo audio buffer is incomplete."
        }
        val outputBuffer = replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.LITTLE_ENDIAN)
        val source = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        if (encoding == C.ENCODING_PCM_16BIT) {
            while (source.hasRemaining()) {
                outputBuffer.putShort((source.short * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                outputBuffer.putShort((source.short * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        } else {
            while (source.hasRemaining()) {
                outputBuffer.putFloat((source.float * leftGain).coerceIn(-1f, 1f))
                outputBuffer.putFloat((source.float * rightGain).coerceIn(-1f, 1f))
            }
        }

        source.position(source.limit())
        outputBuffer.flip()
    }

    companion object {
        const val MIN_BALANCE = -1f
        const val MAX_BALANCE = 1f
        const val CENTER_BALANCE = 0f
    }
}
