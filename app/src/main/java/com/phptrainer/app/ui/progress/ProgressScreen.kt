package com.phptrainer.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.R
import com.phptrainer.app.data.db.MockSessionEntity
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.ui.Overview
import com.phptrainer.app.ui.components.SectionCard

@Composable
fun ProgressScreen(overview: Overview, lang: ContentLang, mocks: List<MockSessionEntity> = emptyList()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        SectionCard {
            Row2(stringResource(R.string.progress_total), overview.totalQuestions.toString())
            Row2(stringResource(R.string.progress_studied), overview.studied.toString())
            Row2(stringResource(R.string.progress_mastered), overview.mastered.toString())
            Row2(stringResource(R.string.progress_accuracy), overview.accuracy14d?.let { "$it%" } ?: "—")
            Row2(stringResource(R.string.home_streak), overview.streak.toString())
        }
        if (mocks.isNotEmpty()) {
            SectionCard(stringResource(R.string.mock_history)) {
                val format = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                mocks.take(10).forEach { m ->
                    Row2(format.format(java.util.Date(m.startedAt)) + " · " + (m.durationMs / 60_000) + " min", "${m.score}%")
                }
            }
        }

        SectionCard(stringResource(R.string.progress_activity)) {
            ActivityBars(overview.activity14d)
        }
        SectionCard(stringResource(R.string.progress_by_topic)) {
            overview.topics.forEach { t ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text(t.topic.title.get(lang), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${t.mastered} / ${t.studied} / ${t.total}", style = MaterialTheme.typography.labelMedium)
                    }
                    // Lighter bar: studied; darker bar: mastered.
                    Box {
                        LinearProgressIndicator(
                            progress = { if (t.total == 0) 0f else t.studied.toFloat() / t.total },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        )
                        LinearProgressIndicator(
                            progress = { if (t.total == 0) 0f else t.mastered.toFloat() / t.total },
                            modifier = Modifier.fillMaxWidth(),
                            trackColor = androidx.compose.ui.graphics.Color.Transparent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActivityBars(values: List<Int>) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEach { v ->
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((v.toFloat() / max).coerceAtLeast(0.02f))
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(
                            if (v == 0) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                        ),
                )
            }
        }
    }
}
