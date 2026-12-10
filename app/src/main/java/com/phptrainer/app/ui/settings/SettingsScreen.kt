package com.phptrainer.app.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.phptrainer.app.BuildConfig
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.settings.SettingsRepository
import com.phptrainer.app.ui.Overview
import com.phptrainer.app.ui.components.SectionCard
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    overview: Overview,
    repository: SettingsRepository,
    onReset: () -> Unit,
    onMessage: (String) -> Unit,
    backup: com.phptrainer.app.data.BackupRepository? = null,
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val exported = stringResource(R.string.backup_exported)
    val imported = stringResource(R.string.backup_imported)
    val failed = stringResource(R.string.backup_failed)
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null && backup != null) scope.launch {
            val ok = runCatching {
                val text = backup.export()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
                }
            }.isSuccess
            onMessage(if (ok) exported else failed)
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && backup != null) scope.launch {
            val ok = runCatching {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }
                backup.import(text)
            }.isSuccess
            onMessage(if (ok) imported else failed)
        }
    }
    val settings = overview.settings
    var confirmReset by remember { mutableStateOf(false) }
    val resetDone = stringResource(R.string.settings_reset_done)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard(stringResource(R.string.settings_ui_language)) {
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
            val options = listOf("" to stringResource(R.string.settings_lang_system), "en" to "English", "ru" to "Русский")
            Segmented(options.map { it.second }, options.indexOfFirst { it.first == current }.coerceAtLeast(0)) { i ->
                val tag = options[i].first
                AppCompatDelegate.setApplicationLocales(
                    if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                )
            }
        }

        SectionCard(stringResource(R.string.settings_content_language)) {
            Segmented(listOf("English", "Русский"), if (settings.contentLang == ContentLang.EN) 0 else 1) { i ->
                scope.launch { repository.setContentLang(if (i == 0) ContentLang.EN else ContentLang.RU) }
            }
            Text(
                stringResource(R.string.settings_content_language_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(stringResource(R.string.settings_answer_mode)) {
            Segmented(
                listOf(stringResource(R.string.settings_answer_choice), stringResource(R.string.settings_answer_open)),
                if (settings.choiceMode) 0 else 1,
            ) { i -> scope.launch { repository.setChoiceMode(i == 0) } }
            Text(
                stringResource(R.string.settings_answer_mode_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(stringResource(R.string.settings_new_per_day)) {
            val values = listOf(5, 10, 15, 20, 30)
            Segmented(values.map(Int::toString), values.indexOf(settings.newPerDay)) { i ->
                scope.launch { repository.setNewPerDay(values[i]) }
            }
        }

        SectionCard(stringResource(R.string.settings_session_size)) {
            val values = listOf(10, 20, 30, 50)
            Segmented(values.map(Int::toString), values.indexOf(settings.sessionSize)) { i ->
                scope.launch { repository.setSessionSize(values[i]) }
            }
        }

        SectionCard(stringResource(R.string.settings_speech_rate)) {
            val values = listOf(0.75f, 0.9f, 1.0f, 1.15f)
            Segmented(values.map { "×$it" }, values.indexOf(settings.speechRate).coerceAtLeast(0)) { i ->
                scope.launch { repository.setSpeechRate(values[i]) }
            }
            Text(
                stringResource(R.string.settings_speech_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(stringResource(R.string.reminder_setting)) {
            val hours = listOf<Int?>(null, 8, 12, 19, 21)
            val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) {}
            Segmented(
                hours.map { h -> h?.let { "%02d:00".format(it) } ?: stringResource(R.string.reminder_off) },
                hours.indexOf(settings.reminderHour).coerceAtLeast(0),
            ) { i ->
                val hour = hours[i]
                if (hour != null && android.os.Build.VERSION.SDK_INT >= 33) {
                    notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
                com.phptrainer.app.Reminders.schedule(context, hour)
                scope.launch { repository.setReminderHour(hour) }
            }
        }

        if (backup != null) {
            SectionCard(stringResource(R.string.backup_title)) {
                Text(
                    stringResource(R.string.backup_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("php-interview-coach-backup.json") }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_export))
                    }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_import))
                    }
                }
            }
        }

        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_reset), color = MaterialTheme.colorScheme.error)
        }

        Text(
            stringResource(R.string.settings_about, BuildConfig.VERSION_NAME, overview.totalQuestions),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            text = { Text(stringResource(R.string.settings_reset_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onReset()
                    onMessage(resetDone)
                }) { Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}
