package com.phptrainer.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.phptrainer.app.R
import com.phptrainer.app.data.answer.FluencyReport
import com.phptrainer.app.speech.DictationError
import com.phptrainer.app.ui.theme.LocalExtraColors

/** Speaker button: plays text with TTS, turns into a stop button while that text is spoken. */
@Composable
fun SpeakButton(speaking: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            if (speaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
            stringResource(R.string.session_listen),
            tint = if (speaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Returns a function that runs [onGranted] once RECORD_AUDIO is granted, asking for it if needed.
 */
@Composable
fun rememberMicPermission(onGranted: () -> Unit, onDenied: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onGranted() else onDenied()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            onGranted()
        } else {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

@Composable
fun DictationErrorText(error: DictationError) {
    Text(
        stringResource(
            when (error) {
                DictationError.NO_PERMISSION -> R.string.session_mic_denied
                DictationError.UNAVAILABLE -> R.string.session_dictation_unavailable
                DictationError.NETWORK -> R.string.session_dictation_network
                DictationError.OTHER -> R.string.session_dictation_error
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
fun FluencyPanel(report: FluencyReport, modifier: Modifier = Modifier) {
    val extra = LocalExtraColors.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.fluency_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            val pace = stringResource(
                when (report.pace) {
                    FluencyReport.Pace.SLOW -> R.string.fluency_pace_slow
                    FluencyReport.Pace.GOOD -> R.string.fluency_pace_good
                    FluencyReport.Pace.FAST -> R.string.fluency_pace_fast
                    FluencyReport.Pace.UNKNOWN -> R.string.fluency_pace_unknown
                },
            )
            val wpm = if (report.wordsPerMinute > 0) stringResource(R.string.fluency_wpm, report.wordsPerMinute) + " — " else ""
            Text(
                stringResource(R.string.fluency_words, report.words) + " · " + wpm + pace,
                style = MaterialTheme.typography.bodyMedium,
                color = if (report.pace == FluencyReport.Pace.GOOD) extra.correct else MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                if (report.fillers.isEmpty()) {
                    stringResource(R.string.fluency_no_fillers)
                } else {
                    stringResource(
                        R.string.fluency_fillers,
                        report.fillers.entries.joinToString { "“${it.key}” ×${it.value}" },
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (report.longPauses > 0) {
                Text(stringResource(R.string.fluency_pauses, report.longPauses), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
