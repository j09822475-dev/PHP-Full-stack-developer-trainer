package com.phptrainer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phptrainer.app.ui.theme.ExtraColors
import com.phptrainer.app.ui.theme.LocalExtraColors

enum class LineMark { NONE, SELECTED, CORRECT, WRONG, MISSED }

/**
 * Highlighted, horizontally scrollable code with line numbers.
 * When [onLineClick] is set the lines become tappable (used by "find the bug").
 */
@Composable
fun CodeBlock(
    code: String,
    lang: String,
    modifier: Modifier = Modifier,
    lineMarks: Map<Int, LineMark> = emptyMap(),
    onLineClick: ((Int) -> Unit)? = null,
) {
    val colors = LocalExtraColors.current
    val lines = remember(code) { code.trimEnd('\n').split('\n') }
    val highlighted = remember(code, lang, colors) { highlightLines(lines, lang, colors) }
    val digits = lines.size.toString().length
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.codeBackground)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(vertical = 8.dp),
    ) {
        val scroll = rememberScrollState()
        Row(Modifier.fillMaxWidth()) {
            Column {
                lines.indices.forEach { idx ->
                    Text(
                        text = (idx + 1).toString(),
                        modifier = Modifier
                            .width((digits * 9 + 16).dp)
                            .lineBackground(lineMarks[idx + 1], colors)
                            .padding(end = 8.dp),
                        textAlign = TextAlign.End,
                        style = codeStyle(colors.codeLineNumber),
                    )
                }
            }
            Column(Modifier.horizontalScroll(scroll)) {
                highlighted.forEachIndexed { idx, line ->
                    val lineNo = idx + 1
                    Text(
                        text = line,
                        softWrap = false,
                        style = codeStyle(colors.codeText),
                        modifier = Modifier
                            .lineBackground(lineMarks[lineNo], colors)
                            .let { m -> if (onLineClick != null) m.testTag("code_line").clickable { onLineClick(lineNo) } else m }
                            .padding(end = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun codeStyle(color: Color) = MaterialTheme.typography.bodyMedium.copy(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    lineHeight = 20.sp,
    color = color,
)

@Composable
private fun Modifier.lineBackground(mark: LineMark?, colors: ExtraColors): Modifier = when (mark) {
    LineMark.SELECTED -> background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
    LineMark.CORRECT -> background(colors.correct.copy(alpha = 0.28f))
    LineMark.WRONG -> background(colors.wrong.copy(alpha = 0.28f))
    LineMark.MISSED -> background(colors.correct.copy(alpha = 0.16f))
    else -> this
}

private fun highlightLines(lines: List<String>, lang: String, colors: ExtraColors): List<AnnotatedString> {
    // Tokenize the whole snippet so multi-line comments and strings colour correctly.
    val code = lines.joinToString("\n")
    val tokens = SyntaxHighlighter.tokenize(code, lang)
    val full = buildAnnotatedString {
        append(code)
        tokens.forEach { t ->
            val color = when (t.kind) {
                TokenKind.KEYWORD -> colors.codeKeyword
                TokenKind.STRING -> colors.codeString
                TokenKind.COMMENT -> colors.codeComment
                TokenKind.VARIABLE -> colors.codeVariable
                TokenKind.NUMBER -> colors.codeNumber
                TokenKind.TYPE -> colors.codeType
                TokenKind.PLAIN -> return@forEach
            }
            addStyle(SpanStyle(color = color), t.start, t.end)
        }
    }
    var offset = 0
    return lines.map { line ->
        val piece = full.subSequence(offset, offset + line.length)
        offset += line.length + 1
        piece
    }
}
