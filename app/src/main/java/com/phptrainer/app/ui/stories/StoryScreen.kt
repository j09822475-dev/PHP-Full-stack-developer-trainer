package com.phptrainer.app.ui.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.star.Competency
import com.phptrainer.app.data.star.StarStory
import com.phptrainer.app.ui.components.SpeakButton
import com.phptrainer.app.ui.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoryScreen(vm: StoryViewModel, lang: ContentLang, isNew: Boolean, onClose: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val speaking by vm.speakingId.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.story_title_edit)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.session_close))
                    }
                },
                actions = {
                    if (!isNew) {
                        IconButton(onClick = { vm.delete(onClose) }) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.story_delete))
                        }
                    }
                    TextButton(onClick = { vm.save(onClose) }, modifier = Modifier.testTag("save_story")) {
                        Text(stringResource(R.string.story_save))
                    }
                },
            )
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.padding(padding).fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Scaffold
        }
        val story = state.story
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Field(story.title, R.string.story_field_title, "story_title", 1) { v -> vm.edit { it.copy(title = v) } }
            Field(story.situation, R.string.story_field_situation, "story_situation", 2) { v -> vm.edit { it.copy(situation = v) } }
            Field(story.task, R.string.story_field_task, "story_task", 2) { v -> vm.edit { it.copy(task = v) } }
            Field(story.action, R.string.story_field_action, "story_action", 4) { v -> vm.edit { it.copy(action = v) } }
            Field(story.result, R.string.story_field_result, "story_result", 2) { v -> vm.edit { it.copy(result = v) } }

            Text(stringResource(R.string.story_competencies), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Competency.entries.forEach { c ->
                    FilterChip(
                        selected = c in story.competencies,
                        onClick = { vm.toggle(c) },
                        label = { Text(stringResource(c.labelRes())) },
                    )
                }
            }

            ReportCard(state.report.words, state.report.seconds, state.report.hints.map { stringResource(it.labelRes()) })

            if (story.fullText.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.story_rehearse), modifier = Modifier.weight(1f))
                        SpeakButton(speaking?.startsWith("story:") == true, onClick = vm::rehearse)
                    }
                }
            }

            Text(stringResource(R.string.story_fits), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val fitting = state.fitting
            if (fitting.isEmpty()) {
                Text(
                    stringResource(R.string.story_fits_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            fitting.forEach { q -> Text("• " + q.prompt.get(lang), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Field(value: String, label: Int, tag: String, minLines: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        minLines = minLines,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun ReportCard(words: Int, seconds: Int, hints: List<String>) {
    val extra = LocalExtraColors.current
    Surface(
        color = if (hints.isEmpty()) extra.correctContainer else MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.story_check), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.story_length, words, seconds), style = MaterialTheme.typography.bodySmall)
            if (hints.isEmpty()) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = extra.correct)
                    Text(stringResource(R.string.story_all_good), color = extra.correct, modifier = Modifier.padding(start = 6.dp))
                }
            }
            hints.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/** Number of stories per competency, for the coverage view. */
fun coverage(stories: List<StarStory>): Map<Competency, Int> =
    Competency.entries.associateWith { c -> stories.count { c in it.competencies } }
