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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.phptrainer.app.R
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.LocalizedText
import com.phptrainer.app.data.MockReport
import com.phptrainer.app.data.RoundKind
import com.phptrainer.app.data.content.KeyPoint
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.content.Severity
import com.phptrainer.app.data.srs.Rating
import com.phptrainer.app.data.star.StarAnalyzer
import com.phptrainer.app.data.star.StarStory
import com.phptrainer.app.data.star.competencies
import com.phptrainer.app.ui.stories.labelRes
import com.phptrainer.app.ui.components.SpeakBoth
import com.phptrainer.app.ui.components.Bilingual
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
                state.finished && state.report != null -> MockReportView(state.report!!, onClose)
                state.finished -> Finished(state, onClose)
                state.card != null -> CardContent(state, viewModel)
            }
        }
    }
}

@Composable
private fun RoundBanner(mock: MockUi) {
    Surface(
        color = if (mock.overTime) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("round_banner"),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.mock_round, mock.roundIndex + 1, mock.roundCount, stringResource(mock.kind.labelRes())),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                clock(mock.elapsedMs) + " / " + clock(mock.kind.limitMs),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = if (mock.overTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

private fun clock(ms: Long): String = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

fun RoundKind.labelRes(): Int = when (this) {
    RoundKind.INTRO -> R.string.round_intro
    RoundKind.TECHNICAL -> R.string.round_technical
    RoundKind.SYSTEM_DESIGN -> R.string.round_design
    RoundKind.BEHAVIORAL -> R.string.round_behavioral
}

@Composable
fun MockReportView(report: MockReport, onClose: (() -> Unit)?) {
    val extra = LocalExtraColors.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.mock_report_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.mock_score, report.score),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = if (report.score >= 67) extra.correct else if (report.score >= 40) MaterialTheme.colorScheme.tertiary else extra.wrong,
        )
        Text(
            stringResource(
                when {
                    report.score >= 75 -> R.string.mock_verdict_strong
                    report.score >= 50 -> R.string.mock_verdict_ok
                    else -> R.string.mock_verdict_weak
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        report.rounds.forEach { r ->
            val kind = runCatching { RoundKind.valueOf(r.kind) }.getOrNull() ?: return@forEach
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(kind.labelRes()), fontWeight = FontWeight.SemiBold)
                        Text(
                            clock(r.usedMs) + " / " + clock(r.limitMs) + if (r.overTime) " — " + stringResource(R.string.mock_over_time) else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (r.overTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("${r.score}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (report.weak.isNotEmpty()) {
            Text(stringResource(R.string.mock_weak, report.weak.size), style = MaterialTheme.typography.bodyMedium)
        }
        if (onClose != null) {
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.session_back_home)) }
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
        state.mock?.let { RoundBanner(it) }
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
                Bilingual(q.prompt, lang, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                // Interviews are in English, so the prompt is always read in English.
                SpeakBoth("prompt:${q.id}", q.prompt, speaking, vm::speak)
            }
            when (q.type) {
                QuestionType.CARD -> {
                    OpenQuestion(card, lang, vm, speaking)
                    if (card.phase == Phase.REVEALED && q.competencies.isNotEmpty()) StoriesForQuestion(card, state.stories)
                }
                QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> Choice(card, lang, vm, speaking)
                QuestionType.FIND_BUG -> FindBug(card, vm)
                QuestionType.CODE_REVIEW -> CodeReview(card, lang, vm)
                QuestionType.SYSTEM_DESIGN -> SystemDesign(card, lang, vm, speaking)
            }
            if (card.phase == Phase.REVEALED) {
                q.explanation?.let { Explanation(it, lang) }
            }
        }
        BottomBar(card, vm)
    }
}

@Composable
private fun OpenQuestion(card: Card, lang: ContentLang, vm: SessionViewModel, speaking: String?) {
    val q = card.question
    q.code?.let { CodeBlock(it, q.lang) }
    val choice = card.choice
    if (choice != null) {
        Options(
            card = card,
            options = choice.options.mapIndexed { i, t -> i to t },
            correct = choice.correct,
            multi = true,
            monospace = false,
            lang = lang,
            vm = vm,
            speaking = speaking,
        )
    } else {
        AnswerField(card, Card.MAIN_ANSWER, stringResource(R.string.session_your_answer), vm, minLines = 3)
        card.dictationError?.let { DictationErrorText(it) }
    }
    if (card.phase != Phase.REVEALED) return
    if (choice != null) ResultBanner(card.correct == true)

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
                    SpeakBoth("answer:${q.id}", q.answer, speaking, vm::speak)
                }
                Bilingual(it, lang)
            }
        }
    }
    if (q.keyPoints.isNotEmpty()) {
        Text(stringResource(R.string.session_key_points), style = MaterialTheme.typography.labelLarge)
        KeyPoints(q.keyPoints, 0, card, lang, vm)
        if (card.suggested != null) AutoCheckedNote()
        Text(
            stringResource(R.string.session_covered, card.coveredPoints.size, q.keyPoints.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Text answer with a microphone button; dictation writes into [target]. */
@Composable
private fun AnswerField(card: Card, target: Int, label: String, vm: SessionViewModel, minLines: Int) {
    val listeningHere = card.listening && card.dictationTarget == target
    val requestMic = rememberMicPermission(onGranted = { vm.toggleDictation(target) }, onDenied = vm::onMicDenied)
    OutlinedTextField(
        value = card.answerFor(target),
        onValueChange = { if (target == Card.MAIN_ANSWER) vm.onTyped(it) else vm.onStepTyped(target, it) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().testTag("answer_field"),
        minLines = minLines,
        readOnly = card.phase == Phase.REVEALED || listeningHere,
        trailingIcon = if (card.phase == Phase.ANSWERING) {
            {
                IconButton(onClick = { if (listeningHere) vm.toggleDictation(target) else requestMic() }) {
                    Icon(
                        if (listeningHere) Icons.Filled.Stop else Icons.Filled.Mic,
                        stringResource(if (listeningHere) R.string.session_stop_dictation else R.string.session_dictate),
                        tint = if (listeningHere) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            null
        },
    )
    if (listeningHere) {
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
}

/** Checkable key points; [offset] maps them into [Card.coveredPoints] for multi-step questions. */
@Composable
private fun KeyPoints(points: List<KeyPoint>, offset: Int, card: Card, lang: ContentLang, vm: SessionViewModel) {
    points.forEachIndexed { local, point ->
        val i = offset + local
        Row(
            Modifier.fillMaxWidth().clickable { vm.togglePoint(i) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = i in card.coveredPoints, onCheckedChange = { vm.togglePoint(i) })
            Bilingual(point.text, lang, Modifier.weight(1f))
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
}

/** Points to the user's own STAR stories that fit a behavioural question, or to the gap. */
@Composable
private fun StoriesForQuestion(card: Card, stories: List<StarStory>) {
    val fitting = StarAnalyzer.storiesFor(card.question, stories)
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.session_your_stories),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (fitting.isEmpty()) {
                val names = card.question.competencies.sortedBy { it.ordinal }.map { stringResource(it.labelRes()) }
                Text(stringResource(R.string.session_no_story, names.joinToString()), style = MaterialTheme.typography.bodyMedium)
            }
            fitting.take(3).forEach { Text("• " + it.title, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun AutoCheckedNote() {
    Text(
        stringResource(R.string.session_auto_checked),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CodeReview(card: Card, lang: ContentLang, vm: SessionViewModel) {
    val q = card.question
    val revealed = card.phase == Phase.REVEALED
    val review = card.review
    val marks = buildMap {
        if (!revealed || review == null) {
            card.selectedLines.forEach { put(it, LineMark.SELECTED) }
        } else {
            q.issues.forEachIndexed { i, issue ->
                issue.lines.forEach { line ->
                    when {
                        line in card.selectedLines -> put(line, LineMark.CORRECT)
                        i !in review.found -> put(line, LineMark.MISSED)
                    }
                }
            }
            review.falsePositives.forEach { put(it, LineMark.WRONG) }
        }
    }
    Text(
        stringResource(R.string.review_hint),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    q.code?.let { CodeBlock(it, q.lang, lineMarks = marks, onLineClick = if (revealed) null else vm::toggleLine) }
    if (!revealed || review == null) return

    val extra = LocalExtraColors.current
    Surface(
        color = if (review.ratio >= 0.67) extra.correctContainer else extra.wrongContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.review_summary, review.found.size, q.issues.size),
                color = if (review.ratio >= 0.67) extra.correct else extra.wrong,
                fontWeight = FontWeight.SemiBold,
            )
            if (review.falsePositives.isNotEmpty()) {
                Text(
                    stringResource(R.string.review_extra, review.falsePositives.sorted().joinToString()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    q.issues.forEachIndexed { i, issue ->
        val found = i in review.found
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                if (found) Icons.Filled.CheckCircle else Icons.Outlined.Cancel,
                null,
                tint = if (found) extra.correct else extra.wrong,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SeverityChip(issue.severity)
                    Text(
                        stringResource(R.string.review_lines, issue.lines.joinToString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Bilingual(issue.text, lang)
            }
        }
    }
}

@Composable
private fun SeverityChip(severity: Severity) {
    val (label, color) = when (severity) {
        Severity.CRITICAL -> R.string.severity_critical to MaterialTheme.colorScheme.error
        Severity.MAJOR -> R.string.severity_major to MaterialTheme.colorScheme.tertiary
        Severity.MINOR -> R.string.severity_minor to MaterialTheme.colorScheme.outline
    }
    Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.15f)) {
        Text(
            stringResource(label),
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SystemDesign(card: Card, lang: ContentLang, vm: SessionViewModel, speaking: String?) {
    val q = card.question
    val revealed = card.phase == Phase.REVEALED
    if (!revealed) {
        Text(
            stringResource(R.string.design_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    card.dictationError?.let { DictationErrorText(it) }
    if (revealed) card.fluency?.let { FluencyPanel(it) }
    var offset = 0
    q.steps.forEachIndexed { i, step ->
        val stepOffset = offset
        offset += step.keyPoints.size
        Surface(
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Bilingual(
                    step.title,
                    lang,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    prefix = "${i + 1}. ",
                )
                if (!revealed) {
                    Bilingual(step.hint, lang, style = MaterialTheme.typography.bodySmall)
                    AnswerField(card, i, stringResource(R.string.design_your_notes), vm, minLines = 2)
                } else {
                    Text(
                        card.stepAnswers.getOrElse(i) { "" }.ifBlank { stringResource(R.string.design_no_notes) },
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                    )
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                        Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.Top) {
                            Bilingual(step.reference, lang, Modifier.weight(1f).padding(vertical = 10.dp))
                            val id = "step:${q.id}:$i"
                            SpeakBoth(id, step.reference, speaking, vm::speak)
                        }
                    }
                    KeyPoints(step.keyPoints, stepOffset, card, lang, vm)
                }
            }
        }
    }
    if (revealed) {
        if (card.suggested != null) AutoCheckedNote()
        Text(
            stringResource(R.string.session_covered, card.coveredPoints.size, q.allKeyPoints.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Choice(card: Card, lang: ContentLang, vm: SessionViewModel, speaking: String?) {
    val q = card.question
    q.code?.let { CodeBlock(it, q.lang) }
    Options(
        card = card,
        options = card.optionOrder.map { it to q.options[it] },
        correct = q.correct.toSet(),
        multi = q.correct.size > 1,
        monospace = q.type == QuestionType.CODE_OUTPUT,
        lang = lang,
        vm = vm,
        speaking = speaking,
    )
    if (card.phase == Phase.REVEALED) ResultBanner(card.correct == true)
}

@Composable
private fun Options(
    card: Card,
    options: List<Pair<Int, LocalizedText>>,
    correct: Set<Int>,
    multi: Boolean,
    monospace: Boolean,
    lang: ContentLang,
    vm: SessionViewModel,
    speaking: String?,
) {
    val extra = LocalExtraColors.current
    if (multi) {
        Text(
            stringResource(R.string.session_select_multiple),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    options.forEach { (idx, text) ->
        val selected = idx in card.selectedOptions
        val revealed = card.phase == Phase.REVEALED
        val isCorrect = idx in correct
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
                Bilingual(
                    text,
                    lang,
                    Modifier.weight(1f),
                    fontFamily = if (monospace) FontFamily.Monospace else null,
                )
                // Code output values ("0 2", "undefined") are not worth reading aloud.
                if (!monospace) SpeakBoth("opt:${card.question.id}:${text.en.hashCode()}", text, speaking, vm::speak)
                if (revealed && isCorrect) Icon(Icons.Filled.CheckCircle, null, tint = extra.correct)
                if (revealed && selected && !isCorrect) Icon(Icons.Outlined.Cancel, null, tint = extra.wrong)
            }
        }
    }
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
private fun Explanation(text: LocalizedText, lang: ContentLang) {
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
            Bilingual(text, lang)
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
                    QuestionType.CARD -> card.choice == null || card.selectedOptions.isNotEmpty()
                    QuestionType.SYSTEM_DESIGN -> true
                    QuestionType.CODE_REVIEW -> card.selectedLines.isNotEmpty()
                    QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> card.selectedOptions.isNotEmpty()
                    QuestionType.FIND_BUG -> card.selectedLines.isNotEmpty()
                }
                Button(onClick = vm::reveal, enabled = canCheck, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(
                            if ((q.type == QuestionType.CARD && card.choice == null) || q.type == QuestionType.SYSTEM_DESIGN) {
                                R.string.session_show_answer
                            } else {
                                R.string.session_check
                            },
                        ),
                    )
                }
                return@Column
            }
            // Choice cards give partial credit, so the user still picks a rating (one is suggested).
            val auto = if (card.choice != null) null else card.correct
            val ratings = when (auto) {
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
            if (auto == null) {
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
