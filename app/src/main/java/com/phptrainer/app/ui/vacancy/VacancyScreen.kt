package com.phptrainer.app.ui.vacancy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.R
import com.phptrainer.app.data.VacancyAnalyzer
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.settings.SettingsRepository
import com.phptrainer.app.ui.Overview
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VacancyScreen(
    overview: Overview,
    lang: ContentLang,
    settings: SettingsRepository,
    onPractice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var result by remember { mutableStateOf<VacancyAnalyzer.Result?>(null) }
    LaunchedEffect(Unit) {
        // Restore the last analysed posting.
        if (text.isEmpty()) {
            text = settings.vacancyText.first()
            if (text.isNotBlank()) result = VacancyAnalyzer.analyze(text)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vacancy_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.session_close)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.vacancy_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.vacancy_paste)) },
                minLines = 5,
                maxLines = 12,
                modifier = Modifier.fillMaxWidth().testTag("vacancy_text"),
            )
            Button(
                onClick = {
                    result = VacancyAnalyzer.analyze(text)
                    scope.launch { settings.setVacancyText(text) }
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.vacancy_analyze)) }

            val r = result ?: return@Column
            if (r.skills.isEmpty()) {
                Text(stringResource(R.string.vacancy_nothing))
                return@Column
            }
            val facts = buildList {
                r.seniority?.let { add(it.replaceFirstChar(Char::uppercase)) }
                if (r.remote) add(stringResource(R.string.vacancy_remote))
                r.otherLanguages.forEach { add(stringResource(R.string.vacancy_language, it)) }
            }
            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.labelLarge)

            Text(stringResource(R.string.vacancy_skills, r.skills.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                r.skills.forEach { s ->
                    AssistChip(
                        onClick = {},
                        label = { Text(s.name) },
                        colors = when (s.coverage) {
                            VacancyAnalyzer.Coverage.FULL -> AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            VacancyAnalyzer.Coverage.PARTIAL -> AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.tertiary)
                            VacancyAnalyzer.Coverage.NONE -> AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                        },
                    )
                }
            }
            if (r.gaps.isNotEmpty()) {
                Text(
                    stringResource(R.string.vacancy_gaps, r.gaps.joinToString { it.name }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (r.otherLanguages.isNotEmpty()) {
                Text(stringResource(R.string.vacancy_language_note), style = MaterialTheme.typography.bodySmall)
            }

            Text(stringResource(R.string.vacancy_plan), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val stats = overview.topics.associateBy { it.topic.id }
            // Focus first on topics the posting stresses most and you know least.
            r.topicWeights
                .mapNotNull { (id, w) -> stats[id]?.let { it to w } }
                .sortedByDescending { (s, w) -> w * (1.0 - s.mastered.toDouble() / s.total.coerceAtLeast(1)) }
                .forEach { (s, _) ->
                    val mastery = s.mastered.toFloat() / s.total.coerceAtLeast(1)
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(s.topic.title.get(lang), fontWeight = FontWeight.SemiBold)
                                LinearProgressIndicator(progress = { mastery }, modifier = Modifier.fillMaxWidth(0.9f))
                                Text(
                                    stringResource(R.string.vacancy_mastery, (mastery * 100).toInt(), s.mastered, s.total),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            FilledTonalButton(onClick = { onPractice(s.topic.id) }) { Text(stringResource(R.string.topic_practice)) }
                        }
                    }
                }
        }
    }
}
