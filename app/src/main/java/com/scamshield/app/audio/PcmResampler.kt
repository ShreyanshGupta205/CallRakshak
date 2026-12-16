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
        inputSampleRateHz: Int,
        numBands: Int = 1,
        treatSmallFloatAsNormalized: Boolean = true
    ): ShortArray {
        if (numFrames <= 0 || numChannels <= 0 || inputSampleRateHz <= 0) {
            return ShortArray(0)
        }

        val bands = numBands.coerceAtLeast(1)
        val readOnly = buffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        val remainingBytes = readOnly.remaining()
        if (remainingBytes < 2) return ShortArray(0)

        val singleBandSamples = numFrames * numChannels
        val allBandsSamples = bands * numFrames * numChannels
        val isFloatPcm = when {
            remainingBytes >= allBandsSamples * 4 -> true
            bands == 1 && remainingBytes >= singleBandSamples * 4 -> true
            remainingBytes == singleBandSamples * 4 && remainingBytes != allBandsSamples * 2 -> true
            else -> false
        }

        val monoInput: ShortArray
        if (isFloatPcm) {
            val availableFloats = remainingBytes / 4
            val maxFrames = minOf(numFrames, availableFloats / numChannels)
            if (maxFrames <= 0) return ShortArray(0)

            val rawMono = FloatArray(maxFrames)
            var peakAbs = 0f
            if (numChannels == 1) {
                for (i in 0 until maxFrames) {
                    val v = readOnly.float
                    val clean = if (v.isFinite()) v else 0f
                    rawMono[i] = clean
                    val a = kotlin.math.abs(clean)
                    if (a > peakAbs) peakAbs = a
                }
            } else {
                for (i in 0 until maxFrames) {
                    var sum = 0f
                    for (c in 0 until numChannels) {
                        val v = readOnly.float
                        if (v.isFinite()) sum += v
                    }
                    val avg = sum / numChannels
                    rawMono[i] = avg
                    val a = kotlin.math.abs(avg)
                    if (a > peakAbs) peakAbs = a
                }
            }

            // WebRTC AudioBuffer uses either normalized [-1, 1] or S16-scaled [-32768, 32767] floats.
            val scale = if (treatSmallFloatAsNormalized && peakAbs <= 2.0f) 32767.0f else 1.0f
            monoInput = ShortArray(maxFrames) { idx ->
                (rawMono[idx] * scale)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        } else {
            val availableShorts = remainingBytes / 2
            val maxFrames = minOf(numFrames, availableShorts / numChannels)
            if (maxFrames <= 0) return ShortArray(0)

            monoInput = ShortArray(maxFrames)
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
        }

        // In WebRTC split-band APM (e.g. 32kHz -> 2 bands x 160 frames, 48kHz -> 3 bands x 160 frames),
        // band 0 is already 16kHz baseband PCM (160 samples per 10ms). Do not double-decimate it.
        val isSplitBand16kBaseband = bands > 1 && numFrames <= 200 &&
            (inputSampleRateHz / bands in 15_000..17_000)
        val effectiveInputRate = if (isSplitBand16kBaseband) {
            AudioFrame.TARGET_SAMPLE_RATE_HZ
        } else {
            inputSampleRateHz
        }

        return resampleMono(monoInput, effectiveInputRate, AudioFrame.TARGET_SAMPLE_RATE_HZ)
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
