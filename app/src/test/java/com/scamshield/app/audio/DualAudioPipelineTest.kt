package com.scamshield.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class DualAudioPipelineTest {

    @Test
    fun pcmResampler_converts48kStereoTo16kMonoWithoutMutatingSourcePosition() {
        val frames48k = 480 // 10ms at 48kHz
        val channels = 2
        val buffer = ByteBuffer.allocate(frames48k * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames48k) {
            buffer.putShort(6000)
            buffer.putShort(2000) // stereo average = 4000
        }
        buffer.flip()

        val initialPos = buffer.position()
        val resampled = PcmResampler.toMono16k(
            buffer = buffer,
            numFrames = frames48k,
            numChannels = channels,
            inputSampleRateHz = 48_000
        )

        assertEquals(initialPos, buffer.position())
        assertEquals(160, resampled.size) // 10ms at 16kHz
        assertTrue(resampled.all { it.toInt() == 4000 })
        assertTrue(PcmResampler.calculateNormalizedRms(resampled) > 0.1f)
    }

    @Test
    fun boundedAudioQueue_dropsOldestAndClearsPcmOnReset() {
        val queue = BoundedAudioQueue(capacity = 3)
        val firstSamples = shortArrayOf(100, 200, 300)
        assertTrue(queue.enqueue(AudioFrame(SpeakerIdentity.LOCAL_USER, firstSamples, 16000, 1L, 1L, 0.1f)))
        assertTrue(queue.enqueue(AudioFrame(SpeakerIdentity.LOCAL_USER, shortArrayOf(400), 16000, 2L, 2L, 0.2f)))
        assertTrue(queue.enqueue(AudioFrame(SpeakerIdentity.LOCAL_USER, shortArrayOf(500), 16000, 3L, 3L, 0.3f)))
        // 4th insert drops oldest (seq 1)
        assertFalse(queue.enqueue(AudioFrame(SpeakerIdentity.LOCAL_USER, shortArrayOf(600), 16000, 4L, 4L, 0.4f)))

        assertEquals(3, queue.size())
        assertEquals(1L, queue.totalDropped)
        assertTrue(firstSamples.all { it == 0.toShort() }) // wiped from memory

        val oldestRemaining = queue.poll()
        assertNotNull(oldestRemaining)
        assertEquals(2L, oldestRemaining!!.sequenceNumber)

        queue.resetCounters()
        assertEquals(0, queue.size())
    }

    @Test
    fun dualAudioPipeline_keepsLocalAndRemoteStreamsIndependent() {
        val pipeline = DualAudioPipeline()
        val localPcm = ShortArray(160) { 10000 }
        val remotePcm = ShortArray(160) { 2000 }

        pipeline.injectDiagnosticBuffer(SpeakerIdentity.LOCAL_USER, localPcm, 16_000)
        pipeline.injectDiagnosticBuffer(SpeakerIdentity.REMOTE_CALLER, remotePcm, 16_000)

        val diag = pipeline.diagnostics.value
        assertEquals(1L, diag.localStream.framesReceived)
        assertEquals(1L, diag.remoteStream.framesReceived)
        assertTrue(diag.localStream.audioLevel > diag.remoteStream.audioLevel)
        assertEquals(SpeakerIdentity.LOCAL_USER, pipeline.localQueue.poll()?.speaker)
        assertEquals(SpeakerIdentity.REMOTE_CALLER, pipeline.remoteQueue.poll()?.speaker)

        pipeline.reset()
        assertFalse(pipeline.diagnostics.value.isActive)
        assertEquals(0, pipeline.localQueue.size())
        assertEquals(0, pipeline.remoteQueue.size())
    }

    @Test
    fun pcmResampler_handlesWebRtcSplitBandFloat32At32kHzAnd48kHzWithoutDoubleDecimation() {
        // 32kHz WebRTC split-band: 2 bands x 160 frames/band x 1 channel x 4 bytes/float
        val bands32k = 2
        val framesPerBand = 160
        val buf32k = ByteBuffer.allocate(bands32k * framesPerBand * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (b in 0 until bands32k) {
            for (i in 0 until framesPerBand) {
                buf32k.putFloat(if (b == 0) 0.25f else 0.0f) // normalized [-1, 1]
            }
        }
        buf32k.flip()

        val out16kFrom32k = PcmResampler.toMono16k(
            buffer = buf32k,
            numFrames = framesPerBand,
            numChannels = 1,
            inputSampleRateHz = 32_000,
            numBands = bands32k,
            treatSmallFloatAsNormalized = true
        )
        assertEquals(160, out16kFrom32k.size)
        assertTrue(out16kFrom32k.all { it in 8100..8300 }) // 0.25 * 32767 ≈ 8191

        // 48kHz WebRTC split-band with S16-scaled floats: 3 bands x 160 frames
        val bands48k = 3
        val buf48k = ByteBuffer.allocate(bands48k * framesPerBand * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (b in 0 until bands48k) {
            for (i in 0 until framesPerBand) {
                buf48k.putFloat(if (b == 0) 4000.0f else 0.0f)
            }
        }
        buf48k.flip()

        val out16kFrom48k = PcmResampler.toMono16k(
            buffer = buf48k,
            numFrames = framesPerBand,
            numChannels = 1,
            inputSampleRateHz = 48_000,
            numBands = bands48k,
            treatSmallFloatAsNormalized = false
        )
        assertEquals(160, out16kFrom48k.size)
        assertTrue(out16kFrom48k.all { it.toInt() == 4000 })
    }
}
