package com.maud.app.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveRecording(
    val isRecording: Boolean = false,
    val recordingId: String? = null,
    val startedAt: Long = 0L,
)

object RecordingState {
    private val _state = MutableStateFlow(ActiveRecording())
    val state: StateFlow<ActiveRecording> = _state.asStateFlow()

    fun setActive(isRecording: Boolean, recordingId: String?, startedAt: Long) {
        _state.value = ActiveRecording(isRecording, recordingId, startedAt)
    }
}
