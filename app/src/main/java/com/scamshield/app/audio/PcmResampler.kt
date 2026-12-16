package com.scamshield.app.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Converts interleaved 16-bit PCM ByteBuffers from WebRTC into mono 16kHz PCM samples
 * without mutating the source ByteBuffer's position/limit.
 */
object PcmResampler {

    fun toMono16k(
        buffer: ByteBuffer,
        numFrames: Int,
        numChannels: Int,
        inputSampleRateHz: Int
    ): ShortArray {
        if (numFrames <= 0 || numChannels <= 0 || inputSampleRateHz <= 0) {
            return ShortArray(0)
        }

        val readOnly = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        val availableShorts = readOnly.remaining() / 2
        val maxFrames = minOf(numFrames, availableShorts / numChannels)
        if (maxFrames <= 0) return ShortArray(0)

        val monoInput = ShortArray(maxFrames)
        if (numChannels == 1) {
            for (i in 0 until maxFrames) {
                monoInput[i] = readOnly.short
            }
        } else {
            for (i in 0 until maxFrames) {
                var sum = 0
                for (c in 0 until numChannels) {
                    sum += readOnly.short.toInt()
                }
                monoInput[i] = (sum / numChannels).toShort()
            }
        }

        return resampleMono(monoInput, inputSampleRateHz, AudioFrame.TARGET_SAMPLE_RATE_HZ)
    }

    fun resampleMono(
        input: ShortArray,
        inputSampleRateHz: Int,
        targetSampleRateHz: Int = AudioFrame.TARGET_SAMPLE_RATE_HZ
    ): ShortArray {
        if (input.isEmpty() || inputSampleRateHz <= 0 || targetSampleRateHz <= 0) {
            return ShortArray(0)
        }
        if (inputSampleRateHz == targetSampleRateHz) {
            return input.copyOf()
        }

        // Exact integer decimation fast-path (e.g., 48kHz -> 16kHz = 3:1)
        if (inputSampleRateHz % targetSampleRateHz == 0) {
            val factor = inputSampleRateHz / targetSampleRateHz
            val outSize = input.size / factor
            val out = ShortArray(outSize)
            for (i in 0 until outSize) {
                out[i] = input[i * factor]
            }
            return out
        }

        val ratio = inputSampleRateHz.toDouble() / targetSampleRateHz.toDouble()
        val outSize = maxOf(1, (input.size / ratio).toInt())
        val out = ShortArray(outSize)
        for (i in 0 until outSize) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = minOf(idx0 + 1, input.lastIndex)
            val frac = srcPos - idx0
            val interpolated = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = interpolated.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun calculateNormalizedRms(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f
        var sumSq = 0.0
        for (s in samples) {
            val norm = s.toDouble() / 32768.0
            sumSq += norm * norm
        }
        return sqrt(sumSq / samples.size).toFloat().coerceIn(0f, 1f)
    }
}
