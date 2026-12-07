package com.phptrainer.app.ui.english

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.Phrase
import com.phptrainer.app.ui.components.SmallChip
import com.phptrainer.app.ui.components.SpeakButton
import com.phptrainer.app.ui.stories.coverage
import com.phptrainer.app.ui.stories.labelRes
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button

@Composable
fun EnglishScreen(
    vm: EnglishViewModel,
    lang: ContentLang,
    onOpenStudio: (String) -> Unit,
    onOpenStory: (Long) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val speaking by vm.speakingId.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.english_tab_phrases)) })
            Tab(tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.english_tab_speaking)) })
            Tab(tab == 2, onClick = { tab = 2 }, text = { Text(stringResource(R.string.english_tab_stories)) })
        }
        if (state.loading) {
            Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            return@Column
        }
        when (tab) {
            0 -> Phrases(state, speaking, vm::speak)
            1 -> Speaking(state, lang, onOpenStudio)
            else -> Stories(state, onOpenStory)
        }
    }
}

@Composable
private fun Phrases(state: EnglishUiState, speaking: String?, speak: (String, String) -> Unit) {
    var hide by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("phrases"),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.english_hide_translation),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = hide, onCheckedChange = { hide = it })
            }
        }
        state.phrases.forEach { category ->
            item(key = "h:" + category.id) {
                Text(
                    category.title.en + (category.title.ru?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                )
            }
            items(category.phrases, key = { category.id + ":" + it.en }) { phrase ->
                PhraseCard(phrase, hide, speaking == "phrase:" + phrase.en) { speak("phrase:" + phrase.en, phrase.en) }
            }
        }
    }
}

@Composable
private fun PhraseCard(phrase: Phrase, hideTranslation: Boolean, speaking: Boolean, onSpeak: () -> Unit) {
    var revealed by remember(hideTranslation) { mutableStateOf(!hideTranslation) }
    ElevatedCard(Modifier.fillMaxWidth().clickable { revealed = !revealed }) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(phrase.en, style = MaterialTheme.typography.bodyLarge)
                if (revealed) {
                    Text(phrase.ru, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    phrase.note?.let {
                        Text(
                            it.en + (it.ru?.let { ru -> "\n$ru" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.english_tap_translation),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            SpeakButton(speaking, onSpeak)
        }
    }
}

@Composable
private fun Speaking(state: EnglishUiState, lang: ContentLang, onOpenStudio: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                stringResource(R.string.english_speaking_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(state.prompts, key = { it.question.id }) { p ->
            ElevatedCard(Modifier.fillMaxWidth().clickable { onOpenStudio(p.question.id) }.testTag("prompt")) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(p.question.prompt.get(lang), style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallChip(p.topic.title.get(lang))
                            if (p.recordings > 0) SmallChip(stringResource(R.string.english_recordings, p.recordings))
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stories(state: EnglishUiState, onOpenStory: (Long) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                stringResource(R.string.stories_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Text(
                stringResource(R.string.stories_coverage),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                coverage(state.stories.map { it.first }).forEach { (c, n) ->
                    AssistChip(
                        onClick = {},
                        label = { Text(stringResource(c.labelRes()) + " · $n") },
                        colors = if (n == 0) {
                            AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                        } else {
                            AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        },
                    )
                }
            }
        }
        item {
            Button(onClick = { onOpenStory(0) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null)
                Text(stringResource(R.string.stories_new), modifier = Modifier.padding(start = 6.dp))
            }
        }
        if (state.stories.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.stories_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(state.stories, key = { it.first.id }) { (story, report) ->
            ElevatedCard(Modifier.fillMaxWidth().clickable { onOpenStory(story.id) }.testTag("story")) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(story.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        if (story.competencies.isNotEmpty()) {
                            Text(
                                story.competencies.sortedBy { it.ordinal }.map { stringResource(it.labelRes()) }.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (report.ready) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(R.string.stories_ready), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 4.dp))
                            }
                        } else {
                            SmallChip(stringResource(R.string.stories_tips, report.hints.size))
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}
