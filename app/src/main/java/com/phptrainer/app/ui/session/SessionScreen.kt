package com.phptrainer.app.ui.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.srs.Rating
import com.phptrainer.app.ui.components.CodeBlock
import com.phptrainer.app.ui.components.DictationErrorText
import com.phptrainer.app.ui.components.FluencyPanel
import com.phptrainer.app.ui.components.SpeakButton
import com.phptrainer.app.ui.components.rememberMicPermission
import com.phptrainer.app.ui.components.LineMark
import com.phptrainer.app.ui.components.SmallChip
import com.phptrainer.app.ui.components.intervalLabel
import com.phptrainer.app.ui.components.labelRes
import com.phptrainer.app.ui.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(viewModel: SessionViewModel, title: String, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.session_close))
                    }
                },
                actions = {
                    if (state.total > 0 && !state.finished) {
                        Text(
                            stringResource(R.string.session_counter, state.position, state.total),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    IconButton(onClick = viewModel::toggleContentLang) {
                        Icon(Icons.Filled.Translate, stringResource(R.string.session_translate))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.finished -> Finished(state, onClose)
                state.card != null -> CardContent(state, viewModel)
            }
        }
    }
}

@Composable
private fun Finished(state: SessionUiState, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.answered == 0) {
            Text(stringResource(R.string.session_empty), style = MaterialTheme.typography.titleMedium)
        } else {
            Text(stringResource(R.string.session_finished_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.session_finished_stats, state.answered, state.successful))
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onClose) { Text(stringResource(R.string.session_back_home)) }
    }
}

@Composable
private fun CardContent(state: SessionUiState, vm: SessionViewModel) {
    val card = state.card ?: return
    val q = card.question
    val lang = state.contentLang
    val scroll = rememberScrollState()
    val speaking by vm.speakingId.collectAsStateWithLifecycle()
    LaunchedEffect(q.id) { scroll.scrollTo(0) }

    Column(Modifier.fillMaxSize().imePadding()) {
        LinearProgressIndicator(
            progress = { (state.position - 1).toFloat() / state.total.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            Modifier.weight(1f).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                card.topic?.let { SmallChip(it.title.get(lang)) }
                SmallChip(stringResource(q.type.labelRes()))
                SmallChip(stringResource(q.level.labelRes()))
            }
            Row(verticalAlignment = Alignment.Top) {
                Text(q.prompt.get(lang), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                // Interviews are in English, so the prompt is always read in English.
                SpeakButton(speaking == "prompt:${q.id}", onClick = { vm.speak("prompt:${q.id}", q.prompt.en) })
            }
            if (lang == ContentLang.EN && q.prompt.hasTranslation && card.phase == Phase.REVEALED) {
                Text(
                    q.prompt.get(ContentLang.RU),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (q.type) {
                QuestionType.CARD -> OpenQuestion(card, lang, vm, speaking)
                QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> Choice(card, lang, vm)
                QuestionType.FIND_BUG -> FindBug(card, vm)
            }
            if (card.phase == Phase.REVEALED) {
                q.explanation?.let { Explanation(it.get(lang)) }
            }
        }
        BottomBar(card, vm)
    }
}

@Composable
private fun OpenQuestion(card: Card, lang: ContentLang, vm: SessionViewModel, speaking: String?) {
    val q = card.question
    q.code?.let { CodeBlock(it, q.lang) }
    val requestMic = rememberMicPermission(onGranted = vm::toggleDictation, onDenied = vm::onMicDenied)
    OutlinedTextField(
        value = card.typedAnswer,
        onValueChange = vm::onTyped,
        label = { Text(stringResource(R.string.session_your_answer)) },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
        readOnly = card.phase == Phase.REVEALED || card.listening,
        trailingIcon = if (card.phase == Phase.ANSWERING) {
            {
                IconButton(onClick = { if (card.listening) vm.toggleDictation() else requestMic() }) {
                    Icon(
                        if (card.listening) Icons.Filled.Stop else Icons.Filled.Mic,
                        stringResource(if (card.listening) R.string.session_stop_dictation else R.string.session_dictate),
                        tint = if (card.listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            null
        },
    )
    if (card.listening) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(
                progress = { ((card.rmsDb + 2f) / 12f).coerceIn(0.05f, 1f) },
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.session_listening),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    card.dictationError?.let { DictationErrorText(it) }
    if (card.phase != Phase.REVEALED) return

    card.fluency?.let { FluencyPanel(it) }

    q.answer?.let {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.session_reference_answer),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    q.answer.let { a ->
                        SpeakButton(speaking == "answer:${q.id}", onClick = { vm.speak("answer:${q.id}", a.en) })
                    }
                }
                Text(it.get(lang), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (q.keyPoints.isNotEmpty()) {
        Text(stringResource(R.string.session_key_points), style = MaterialTheme.typography.labelLarge)
        q.keyPoints.forEachIndexed { i, point ->
            Row(
                Modifier.fillMaxWidth().clickable { vm.togglePoint(i) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = i in card.coveredPoints, onCheckedChange = { vm.togglePoint(i) })
                Text(point.text.get(lang), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (i in card.autoPoints) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        stringResource(R.string.session_auto_mark),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
        if (card.suggested != null) {
            Text(
                stringResource(R.string.session_auto_checked),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.session_covered, card.coveredPoints.size, q.keyPoints.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Choice(card: Card, lang: ContentLang, vm: SessionViewModel) {
    val q = card.question
    val extra = LocalExtraColors.current
    q.code?.let { CodeBlock(it, q.lang) }
    if (q.correct.size > 1) {
        Text(
            stringResource(R.string.session_select_multiple),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val monospace = q.type == QuestionType.CODE_OUTPUT
    card.optionOrder.forEach { idx ->
        val selected = idx in card.selectedOptions
        val revealed = card.phase == Phase.REVEALED
        val isCorrect = idx in q.correct
        val (container, border) = when {
            revealed && isCorrect -> extra.correctContainer to extra.correct
            revealed && selected -> extra.wrongContainer to extra.wrong
            selected -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant
        }
        Surface(
            onClick = { vm.toggleOption(idx) },
            enabled = !revealed,
            shape = RoundedCornerShape(12.dp),
            color = container,
            border = BorderStroke(if (selected || (revealed && isCorrect)) 2.dp else 1.dp, border),
            modifier = Modifier.fillMaxWidth().testTag("option"),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    q.options[idx].get(lang),
                    modifier = Modifier.weight(1f),
                    fontFamily = if (monospace) FontFamily.Monospace else null,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (revealed && isCorrect) Icon(Icons.Filled.CheckCircle, null, tint = extra.correct)
                if (revealed && selected && !isCorrect) Icon(Icons.Outlined.Cancel, null, tint = extra.wrong)
            }
        }
    }
    if (card.phase == Phase.REVEALED) ResultBanner(card.correct == true)
}

@Composable
private fun FindBug(card: Card, vm: SessionViewModel) {
    val q = card.question
    val revealed = card.phase == Phase.REVEALED
    val marks = buildMap {
        if (!revealed) {
            card.selectedLines.forEach { put(it, LineMark.SELECTED) }
        } else {
            q.bugLines.forEach { put(it, if (it in card.selectedLines) LineMark.CORRECT else LineMark.MISSED) }
            (card.selectedLines - q.bugLines.toSet()).forEach { put(it, LineMark.WRONG) }
        }
    }
    Text(
        stringResource(R.string.session_tap_bug),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    q.code?.let { CodeBlock(it, q.lang, lineMarks = marks, onLineClick = if (revealed) null else vm::toggleLine) }
    if (revealed) {
        ResultBanner(card.correct == true)
        Text(
            stringResource(R.string.session_bug_lines, q.bugLines.joinToString()),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun ResultBanner(correct: Boolean) {
    val extra = LocalExtraColors.current
    Surface(
        color = if (correct) extra.correctContainer else extra.wrongContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(if (correct) R.string.session_correct else R.string.session_wrong),
            color = if (correct) extra.correct else extra.wrong,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun Explanation(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.session_explanation),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BottomBar(card: Card, vm: SessionViewModel) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            if (card.phase == Phase.ANSWERING) {
                val q = card.question
                val canCheck = when (q.type) {
                    QuestionType.CARD -> true
                    QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> card.selectedOptions.isNotEmpty()
                    QuestionType.FIND_BUG -> card.selectedLines.isNotEmpty()
                }
                Button(onClick = vm::reveal, enabled = canCheck, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(
                            if (q.type == QuestionType.CARD) R.string.session_show_answer else R.string.session_check,
                        ),
                    )
                }
                return@Column
            }
            val ratings = when (card.correct) {
                null -> Rating.entries.toList()
                true -> listOf(Rating.HARD, Rating.GOOD, Rating.EASY)
                false -> emptyList()
            }
            if (ratings.isEmpty()) {
                Button(onClick = { vm.rate(Rating.AGAIN) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.session_next))
                }
                return@Column
            }
            if (card.correct == null) {
                Text(
                    card.suggested?.let { stringResource(R.string.session_suggested, stringResource(it.labelRes())) }
                        ?: stringResource(R.string.session_rate),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ratings.forEach { r ->
                    RatingButton(r, card.intervals[r], Modifier.weight(1f), highlight = r == card.suggested) { vm.rate(r) }
                }
            }
        }
    }
}

@Composable
private fun RatingButton(
    rating: Rating,
    interval: Long?,
    modifier: Modifier,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val label = stringResource(rating.labelRes())
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, maxLines = 1)
            if (interval != null) {
                Text(intervalLabel(interval), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (highlight) {
        Button(onClick, modifier.testTag("suggested"), contentPadding = BtnPadding) { content() }
        return
    }
    when (rating) {
        Rating.AGAIN -> OutlinedButton(onClick, modifier, contentPadding = BtnPadding) { content() }
        // With a suggestion, only the suggested button is filled.
        Rating.GOOD -> FilledTonalButton(onClick, modifier, contentPadding = BtnPadding) { content() }
        else -> FilledTonalButton(onClick, modifier, contentPadding = BtnPadding) { content() }
    }
}

private val BtnPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp)


private fun Rating.labelRes(): Int = when (this) {
    Rating.AGAIN -> R.string.rating_again
    Rating.HARD -> R.string.rating_hard
    Rating.GOOD -> R.string.rating_good
    Rating.EASY -> R.string.rating_easy
}
