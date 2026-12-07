package com.phptrainer.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.R
import com.phptrainer.app.data.content.Area
import com.phptrainer.app.data.content.Level
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.srs.Fsrs

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
fun SmallChip(text: String) {
    AssistChip(onClick = {}, label = { Text(text, style = MaterialTheme.typography.labelSmall) })
}

@StringRes
fun QuestionType.labelRes(): Int = when (this) {
    QuestionType.CARD -> R.string.type_card
    QuestionType.QUIZ -> R.string.type_quiz
    QuestionType.CODE_OUTPUT -> R.string.type_code_output
    QuestionType.FIND_BUG -> R.string.type_find_bug
    QuestionType.CODE_REVIEW -> R.string.type_code_review
    QuestionType.SYSTEM_DESIGN -> R.string.type_system_design
}

@StringRes
fun Level.labelRes(): Int = when (this) {
    Level.MIDDLE -> R.string.level_middle
    Level.SENIOR -> R.string.level_senior
}

@StringRes
fun Area.labelRes(): Int = when (this) {
    Area.TECH -> R.string.area_tech
    Area.ENGLISH -> R.string.area_english
    Area.SOFT -> R.string.area_soft
}

@Composable
fun intervalLabel(ms: Long): String {
    val days = ms.toDouble() / Fsrs.DAY
    return when {
        days < 1 -> stringResource(R.string.interval_minutes, (ms / Fsrs.MINUTE).toInt().coerceAtLeast(1))
        days < 60 -> stringResource(R.string.interval_days, Math.round(days).toInt())
        else -> stringResource(R.string.interval_months, days / 30.0)
    }
}
