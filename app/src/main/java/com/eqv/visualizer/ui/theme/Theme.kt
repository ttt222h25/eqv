package com.eqv.visualizer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eqv.visualizer.R
import com.eqv.visualizer.settings.SettingsRepository
import com.eqv.visualizer.settings.ThemeMode

/** Every color of the app's own screens, once for dark and once for day. */
@Immutable
data class Palette(
    val dark: Boolean,
    /** Page background, top to bottom. */
    val bg: Color,
    val bgEnd: Color,
    /** Dialogs and menus (opaque). */
    val surface: Color,
    val surfaceHigh: Color,
    /** Glass panels: fill at the top and the bottom, then the lit rim. */
    val glassTop: Color,
    val glassBottom: Color,
    val rim: Color,
    val rimEnd: Color,
    /** Slider grooves, unselected chips; and the selected chip. */
    val groove: Color,
    val picked: Color,
    val line: Color,
    val text: Color,
    /** Secondary text (values, descriptions). */
    val textDim: Color,
    /** Tertiary text and inactive marks. */
    val textFaint: Color,
    val accent: Color,
    /** The accent, adjusted so small text in it stays readable on [bg]. */
    val accentText: Color,
)

private val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF000000),
    bgEnd = Color(0xFF0B0B0C),
    surface = Color(0xFF1A1A1C),
    surfaceHigh = Color(0xFF2A2A2D),
    glassTop = Color(0x2EFFFFFF),
    glassBottom = Color(0x17FFFFFF),
    rim = Color(0x8AFFFFFF),
    rimEnd = Color(0x24FFFFFF),
    groove = Color(0x1FFFFFFF),
    picked = Color(0x52FFFFFF),
    line = Color(0x40FFFFFF),
    text = Color(0xFFFFFFFF),
    textDim = Color(0xFFBDBEC3),
    textFaint = Color(0xFF8E8F95),
    accent = Color(0xFFF5006F),
    accentText = Color(0xFFFF7DBB),
)

private val DayPalette = Palette(
    dark = false,
    bg = Color(0xFFC4E6F8),
    bgEnd = Color(0xFFE2F3FB),
    surface = Color(0xFFF4FAFD),
    surfaceHigh = Color(0xFFDCEBF3),
    glassTop = Color(0xA6FFFFFF),
    glassBottom = Color(0x73FFFFFF),
    rim = Color(0xFFFFFFFF),
    rimEnd = Color(0x99FFFFFF),
    groove = Color(0x1C17122B),
    picked = Color(0x5217122B),
    line = Color(0x4017122B),
    text = Color(0xFF17122B),
    textDim = Color(0xFF4B4562),
    textFaint = Color(0xFF625D76),
    accent = Color(0xFFF5006F),
    accentText = Color(0xFFB80054),
)

/**
 * The colors in use right now. Backed by snapshot state, so anything that reads them (also
 * inside a Canvas) redraws when the theme changes.
 */
object Tone {
    var palette by mutableStateOf(DarkPalette)
        internal set
    val dark get() = palette.dark
    val bg get() = palette.bg
    val bgEnd get() = palette.bgEnd
    val surface get() = palette.surface
    val surfaceHigh get() = palette.surfaceHigh
    val glassTop get() = palette.glassTop
    val glassBottom get() = palette.glassBottom
    val rim get() = palette.rim
    val rimEnd get() = palette.rimEnd
    val groove get() = palette.groove
    val picked get() = palette.picked
    val line get() = palette.line
    val text get() = palette.text
    val textDim get() = palette.textDim
    val textFaint get() = palette.textFaint
    val accent get() = palette.accent
    val accentText get() = palette.accentText
}

/** Tall, heavy display face (Big Shoulders, OFL): titles, labels, buttons and values. */
val DisplayFont = FontFamily(Font(R.font.big_shoulders_bold, FontWeight.Bold))

private fun display(size: Int, line: Int = size + 5, color: Color = Color.Unspecified) = TextStyle(
    fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.25.sp, color = color,
)

// Long explanations stay in the phone's own font: heavy narrow letters are tiring in paragraphs.
private fun typography(p: Palette) = Typography(
    displayLarge = display(54),
    displayMedium = display(32),
    headlineMedium = display(29),
    headlineSmall = display(26),
    titleMedium = display(21),
    bodyLarge = display(19, 24),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = p.textDim),
    labelLarge = display(18),
    labelMedium = display(17),
    labelSmall = display(15),
)

@Composable
fun EqvTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val settings by remember { SettingsRepository.get(ctx) }.state.collectAsStateWithLifecycle()
    val dark = when (settings.theme) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.DAY -> false
    }
    val p = if (dark) DarkPalette else DayPalette
    if (Tone.palette !== p) Tone.palette = p

    // Dark clock and icons on the day background, light ones on black.
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).run {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colors = base.copy(
        primary = p.accent, onPrimary = Color.White,
        secondary = p.text, onSecondary = p.bg,
        background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text,
        surfaceVariant = p.surfaceHigh, onSurfaceVariant = p.textDim,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surfaceHigh, surfaceContainerHighest = p.surfaceHigh,
        outline = p.line, outlineVariant = p.line, error = p.accentText,
    )
    MaterialTheme(colorScheme = colors, typography = remember(p) { typography(p) }) {
        // Text takes LocalContentColor, which is black unless a Surface sets it.
        CompositionLocalProvider(LocalContentColor provides p.text, content = content)
    }
}
