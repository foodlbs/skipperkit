package com.skipperkit.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/* ── Semantic colors (success / warning) — M3 ColorScheme has no slots for
 *    these, so we ship them via a CompositionLocal alongside the theme. ──── */

data class SkipperSemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

private val DarkSemantic = SkipperSemanticColors(
    success = Color(0xFF7FD89A),
    successContainer = Color(0xFF1D4A33),
    onSuccessContainer = Color(0xFFB6F2C8),
    warning = Color(0xFFF0C750),
    warningContainer = Color(0xFF4A3A05),
    onWarningContainer = Color(0xFFFFE08B),
)

private val LightSemantic = SkipperSemanticColors(
    success = Color(0xFF2E6B49),
    successContainer = Color(0xFFB4F1C7),
    onSuccessContainer = Color(0xFF00210F),
    warning = Color(0xFF7A5900),
    warningContainer = Color(0xFFFFE08B),
    onWarningContainer = Color(0xFF261A00),
)

internal val LocalSkipperSemanticColors =
    staticCompositionLocalOf { DarkSemantic }

/* Brand accents — used as small leading accents only, never as backgrounds.
 * Shown when the app isn't installed (no launcher icon to load); approximate
 * brand colors keep the letter tiles distinguishable. */
internal object Brand {
    val Netflix = Color(0xFFE50914)
    val Prime = Color(0xFF00A8E1)
    val Disney = Color(0xFF1F4FE0)
    val Crunchyroll = Color(0xFFF47521)
    val HboMax = Color(0xFF991EFF)
    val Hulu = Color(0xFF1CE783)
    val Paramount = Color(0xFF0064FF)
    val Peacock = Color(0xFFFFC900)
    val AppleTv = Color(0xFFD7D9DC)

    fun accentFor(packageName: String, displayName: String): Pair<Color, Char> =
        when (packageName) {
            "com.netflix.mediaclient" -> Netflix to 'N'
            "com.amazon.avod.thirdpartyclient" -> Prime to 'P'
            "com.disney.disneyplus" -> Disney to 'D'
            "com.crunchyroll.crunchyroid" -> Crunchyroll to 'C'
            "com.wbd.stream" -> HboMax to 'M'
            "com.hulu.plus" -> Hulu to 'H'
            "com.cbs.app" -> Paramount to 'P'
            "com.peacocktv.peacockandroid" -> Peacock to 'P'
            "com.apple.atve.androidtv.appletv" -> AppleTv to 'A'
            else -> Color(0xFF8E9099) to (displayName.firstOrNull() ?: '?')
        }
}

/* ── Color schemes (calm blue seed) ────────────────────────────────────── */

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF0A305F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD7E3FF),
    secondaryContainer = Color(0xFF3A4759),
    onSecondaryContainer = Color(0xFFD7E3F8),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC4C6CF),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF43474E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A17),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF415F91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF3E4759),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F3FA),
    surfaceContainer = Color(0xFFEDEDF4),
    surfaceContainerHigh = Color(0xFFE7E8EE),
    surfaceContainerHighest = Color(0xFFE2E2E9),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6CF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun SkipperKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val semantic = if (darkTheme) DarkSemantic else LightSemantic
    CompositionLocalProvider(LocalSkipperSemanticColors provides semantic) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
