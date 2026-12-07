package com.phptrainer.app.ui.topics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.ui.Overview
import com.phptrainer.app.ui.components.labelRes

@Composable
fun TopicsScreen(overview: Overview, lang: ContentLang, onPractice: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("topics_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.topics_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        items(overview.topics, key = { it.topic.id }) { stats ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stats.topic.title.get(lang), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(stats.topic.area.labelRes()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        FilledTonalButton(
                            onClick = { onPractice(stats.topic.id) },
                            modifier = Modifier.testTag("practice_" + stats.topic.id),
                        ) {
                            Text(stringResource(R.string.topic_practice))
                        }
                    }
                    stats.topic.description?.let {
                        Text(it.get(lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { if (stats.total == 0) 0f else stats.studied.toFloat() / stats.total },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(R.string.topic_progress, stats.studied, stats.total, stats.due),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
