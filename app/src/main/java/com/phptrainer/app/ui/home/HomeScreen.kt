package com.phptrainer.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.R
import com.phptrainer.app.ui.Overview
import com.phptrainer.app.ui.components.SectionCard

@Composable
fun HomeScreen(overview: Overview, contentRu: Boolean, onStartDaily: () -> Unit, onStartMock: () -> Unit = {}, onVacancy: () -> Unit = {}) {
    if (overview.loading) {
        Box(Modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(stringResource(R.string.home_due), overview.dueNow.toString(), Modifier.weight(1f))
            Stat(stringResource(R.string.home_new), overview.newAvailableToday.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(stringResource(R.string.home_done_today), overview.answeredToday.toString(), Modifier.weight(1f))
            Stat(stringResource(R.string.home_streak), overview.streak.toString(), Modifier.weight(1f))
        }
        val goal = overview.settings.sessionSize
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.home_goal, overview.answeredToday, goal), style = MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(
                progress = { (overview.answeredToday.toFloat() / goal).coerceAtMost(1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val hasWork = overview.dueNow + overview.newAvailableToday > 0
        Button(onClick = onStartDaily, enabled = hasWork, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_start_daily))
        }
        androidx.compose.material3.OutlinedButton(onClick = onStartMock, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.mock_start))
        }
        androidx.compose.material3.OutlinedButton(onClick = onVacancy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.vacancy_title))
        }
        Text(
            stringResource(R.string.mock_start_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!hasWork) {
            Text(stringResource(R.string.home_nothing_due), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        overview.tip?.let { tip ->
            SectionCard(stringResource(R.string.home_tip_title)) {
                Text(
                    if (contentRu) tip.text.ru ?: tip.text.en else tip.text.en,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
