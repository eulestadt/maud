package com.maud.app.recording

import android.media.MediaRecorder
import kotlin.math.max

/**
 * Cheap on-device speech gate using [MediaRecorder.getMaxAmplitude].
 *
 * AssemblyAI bills for full uploaded duration (including silence), so near-silent
 * ~50s chunks are marked skipped and never uploaded. CPU cost is negligible vs
 * continuous AAC encoding already happening in the recorder.
 */
class SilenceGate(
    private val amplitudeThreshold: Int = DEFAULT_AMPLITUDE_THRESHOLD,
    private val minSpeechRatio: Float = DEFAULT_MIN_SPEECH_RATIO,
) {
    private var samples = 0
    private var speechSamples = 0
    private var peakAmplitude = 0

    fun reset() {
        samples = 0
        speechSamples = 0
        peakAmplitude = 0
    }

    /** Sample amplitude since the last call. Safe to call ~every 200ms while recording. */
    fun sample(recorder: MediaRecorder?) {
        if (recorder == null) return
        val amp = try {
            recorder.maxAmplitude
        } catch (_: Exception) {
            return
        }
        samples += 1
        peakAmplitude = max(peakAmplitude, amp)
        if (amp >= amplitudeThreshold) {
            speechSamples += 1
        }
    }

    fun speechRatio(): Float {
        if (samples == 0) return 0f
        return speechSamples.toFloat() / samples.toFloat()
    }

    fun shouldUpload(): Boolean = speechRatio() >= minSpeechRatio

    fun snapshot(): Snapshot = Snapshot(
        samples = samples,
        speechSamples = speechSamples,
        speechRatio = speechRatio(),
        peakAmplitude = peakAmplitude,
        shouldUpload = shouldUpload(),
    )

    data class Snapshot(
        val samples: Int,
        val speechSamples: Int,
        val speechRatio: Float,
        val peakAmplitude: Int,
        val shouldUpload: Boolean,
    )

    companion object {
        /** MediaRecorder amplitude is 0..32767; ~1500 catches quiet speech without room noise. */
        const val DEFAULT_AMPLITUDE_THRESHOLD = 1_500
        /** Skip chunk unless at least ~8% of samples look like speech. */
        const val DEFAULT_MIN_SPEECH_RATIO = 0.08f
        const val SAMPLE_INTERVAL_MS = 200L
    }
}
