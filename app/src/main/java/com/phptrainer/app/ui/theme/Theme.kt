package com.phptrainer.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val PhpBlue = Color(0xFF4F5B93)
private val PhpBlueLight = Color(0xFFB9C3FF)

private val Light = lightColorScheme(
    primary = PhpBlue,
    secondary = Color(0xFF5B5D72),
    tertiary = Color(0xFF0E7C66),
)

private val Dark = darkColorScheme(
    primary = PhpBlueLight,
    secondary = Color(0xFFC4C5DD),
    tertiary = Color(0xFF7BD8BE),
)

/** Colours outside Material roles: answer feedback and code highlighting. */
@Immutable
data class ExtraColors(
    val correct: Color,
    val correctContainer: Color,
    val wrong: Color,
    val wrongContainer: Color,
    val codeBackground: Color,
    val codeText: Color,
    val codeKeyword: Color,
    val codeString: Color,
    val codeComment: Color,
    val codeVariable: Color,
    val codeNumber: Color,
    val codeType: Color,
    val codeLineNumber: Color,
)

private val LightExtra = ExtraColors(
    correct = Color(0xFF1B6E3A), correctContainer = Color(0xFFD3F5DC),
    wrong = Color(0xFFB3261E), wrongContainer = Color(0xFFFADBD8),
    codeBackground = Color(0xFFF5F6FA), codeText = Color(0xFF24292F),
    codeKeyword = Color(0xFF8250DF), codeString = Color(0xFF0A7B3E),
    codeComment = Color(0xFF6E7781), codeVariable = Color(0xFF0550AE),
    codeNumber = Color(0xFFB35900), codeType = Color(0xFF953800),
    codeLineNumber = Color(0xFFA0A6B0),
)

private val DarkExtra = ExtraColors(
    correct = Color(0xFF7DDB9A), correctContainer = Color(0xFF173D24),
    wrong = Color(0xFFFFB4AB), wrongContainer = Color(0xFF5C1A16),
    codeBackground = Color(0xFF161B22), codeText = Color(0xFFE6EDF3),
    codeKeyword = Color(0xFFD2A8FF), codeString = Color(0xFF7EE787),
    codeComment = Color(0xFF8B949E), codeVariable = Color(0xFF79C0FF),
    codeNumber = Color(0xFFFFA657), codeType = Color(0xFFFFA198),
    codeLineNumber = Color(0xFF6E7681),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

@Composable
fun TrainerTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> Dark
        else -> Light
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalExtraColors provides if (darkTheme) DarkExtra else LightExtra,
    ) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
