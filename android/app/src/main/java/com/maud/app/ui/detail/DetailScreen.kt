package com.maud.app.ui.detail

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maud.app.data.RecordingRepository
import com.maud.app.transcription.ActionItemDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: RecordingRepository,
    private val moshi: Moshi,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle["id"])

    val recording = repository.observeRecording(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val segments = repository.observeSegments(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val summary = repository.observeSummary(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun parseBullets(json: String): List<String> {
        val type = Types.newParameterizedType(List::class.java, String::class.java)
        return moshi.adapter<List<String>>(type).fromJson(json).orEmpty()
    }

    fun parseActions(json: String): List<ActionItemDto> {
        val type = Types.newParameterizedType(List::class.java, ActionItemDto::class.java)
        return moshi.adapter<List<ActionItemDto>>(type).fromJson(json).orEmpty()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    recordingId: String,
    onBack: () -> Unit,
    vm: DetailViewModel = hiltViewModel(),
) {
    val recording by vm.recording.collectAsState()
    val segments by vm.segments.collectAsState()
    val summary by vm.summary.collectAsState()
    val context = LocalContext.current

    val exportText = remember(recording, segments, summary) {
        buildString {
            appendLine(recording?.title ?: "Recording")
            appendLine()
            summary?.let {
                appendLine(it.gist)
                appendLine()
                vm.parseBullets(it.bulletsJson).forEach { b -> appendLine("• $b") }
                appendLine()
                vm.parseActions(it.actionItemsJson).forEach { a -> appendLine("[ ] ${a.text}") }
                appendLine()
            }
            segments.forEach { s ->
                appendLine("${formatMs(s.startMs)} ${s.speakerLabel}: ${s.text}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(recording?.title ?: "Recording") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, exportText)
                            }
                            context.startActivity(Intent.createChooser(share, "Export transcript"))
                        }
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Export")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
        ) {
            item {
                Text(
                    "Status: ${recording?.status ?: "…"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(16.dp))
            }

            summary?.let { s ->
                item {
                    Text("Summary", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(s.gist, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    vm.parseBullets(s.bulletsJson).forEach { bullet ->
                        Text("• $bullet", style = MaterialTheme.typography.bodyLarge)
                    }
                    Spacer(Modifier.height(12.dp))
                    val actions = vm.parseActions(s.actionItemsJson)
                    if (actions.isNotEmpty()) {
                        Text("Action items", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        actions.forEach { a ->
                            Text("☐ ${a.text}", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("Transcript", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                }
            }

            items(segments, key = { it.id }) { segment ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        "${formatMs(segment.startMs)} · ${segment.speakerLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(segment.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).toInt()
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
