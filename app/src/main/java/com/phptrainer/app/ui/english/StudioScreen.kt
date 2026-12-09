package com.phptrainer.app.ui.english

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.ui.components.Bilingual
import com.phptrainer.app.ui.components.SpeakButton
import com.phptrainer.app.ui.components.rememberMicPermission
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(vm: StudioViewModel, lang: ContentLang, onClose: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val recordings by vm.recordings.collectAsStateWithLifecycle()
    val speaking by vm.speakingId.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val requestMic = rememberMicPermission(onGranted = vm::toggleRecording, onDenied = vm::onMicDenied)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.studio_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.session_close))
                    }
                },
            )
        },
    ) { padding ->
        val q = state.question
        if (q == null) {
            Box(Modifier.padding(padding).fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(q.prompt.en, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                SpeakButton(speaking == "prompt:${q.id}", onClick = { vm.speak("prompt:${q.id}", q.prompt.en) })
            }
            if (lang == ContentLang.RU && q.prompt.hasTranslation) {
                Text(q.prompt.get(lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.studio_tips), style = MaterialTheme.typography.bodySmall)

            Button(
                onClick = { if (state.recording) vm.toggleRecording() else requestMic() },
                modifier = Modifier.fillMaxWidth(),
                colors = if (state.recording) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Icon(if (state.recording) Icons.Filled.Stop else Icons.Filled.Mic, null, Modifier.size(18.dp))
                Text(
                    if (state.recording) stringResource(R.string.studio_stop, formatDuration(state.elapsedMs))
                    else stringResource(R.string.studio_record),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (state.micError) {
                Text(stringResource(R.string.studio_mic_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Text(stringResource(R.string.studio_my_recordings), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (recordings.isEmpty()) {
                Text(
                    stringResource(R.string.studio_no_recordings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            recordings.forEach { rec ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.togglePlayback(rec) }) {
                            Icon(
                                if (playing == rec.path) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                stringResource(R.string.studio_play),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(format.format(Date(rec.createdAt)), style = MaterialTheme.typography.bodyMedium)
                            Text(formatDuration(rec.durationMs), style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { vm.delete(rec) }) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.studio_delete), tint = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }

            OutlinedButton(onClick = vm::toggleModel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (state.showModel) R.string.studio_model_hide else R.string.studio_model_show))
            }
            if (state.showModel) {
                q.answer?.let { answer ->
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.session_reference_answer),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                SpeakButton(speaking == "answer:${q.id}", onClick = { vm.speak("answer:${q.id}", answer.en) })
                            }
                            Text(answer.en, style = MaterialTheme.typography.bodyMedium)
                            if (lang == ContentLang.RU && answer.hasTranslation) {
                                Text(answer.get(lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Text(stringResource(R.string.studio_shadowing), style = MaterialTheme.typography.bodySmall)
                if (q.keyPoints.isNotEmpty()) {
                    Text(stringResource(R.string.studio_key_points), style = MaterialTheme.typography.labelLarge)
                    q.keyPoints.forEach { Bilingual(it.text, ContentLang.EN, prefix = "• ") }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
