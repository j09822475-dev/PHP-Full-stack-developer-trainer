package com.phptrainer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.LocalizedText

/** The other content language. */
fun ContentLang.other(): ContentLang = if (this == ContentLang.EN) ContentLang.RU else ContentLang.EN

/**
 * Shows [text] in the chosen content language and, when a translation exists, the other
 * language underneath in a smaller muted style. The toggle in the top bar swaps the two.
 */
@Composable
fun Bilingual(
    text: LocalizedText,
    lang: ContentLang,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    prefix: String = "",
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(prefix + text.get(lang), style = style, fontWeight = fontWeight, fontFamily = fontFamily)
        if (text.hasTranslation) {
            Text(
                prefix + text.get(lang.other()),
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                fontFamily = fontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
