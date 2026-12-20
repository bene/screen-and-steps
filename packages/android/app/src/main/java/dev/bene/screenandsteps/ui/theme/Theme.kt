package dev.bene.screenandsteps.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.R

/**
 * fit's "chalk and iron" look: a cool chalk-grey ground, deep steel ink, and the competition
 * bumper-plate colors as the only saturated hues. Green is for steps, blue for screen time,
 * and yellow for the one main action and the crown. Mirrors `packages/ios/Shared/Theme.swift`.
 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    /** Chalk-dusted concrete by day, rubber flooring by night. */
    val ground: Color,
    val surface: Color,
    val sunken: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val line: Color,
    /** Inverted card: ink ground with chalk text. */
    val inkCard: Color,
    val tint: Color,
    val up: Color,
    val down: Color,
    /** The 10 kg plate: steps. */
    val steps: Color,
    /** The 20 kg plate: screen time. */
    val screen: Color,
    /** The 25 kg plate: screen time over par. */
    val over: Color,
) {
    /** The 15 kg plate. Reserved for the one primary action on a screen, and the crown. */
    val yellow = Color(0xFFF4B400)
    val onYellow = Color(0xFF13202D)
    val onInk = Color(0xFFEEF1EE)
}

val LightColors = AppColors(
    isDark = false,
    ground = Color(0xFFE9ECE8), surface = Color(0xFFFAFBF9), sunken = Color(0xFFDDE1DC),
    ink = Color(0xFF13202D), inkSoft = Color(0xFF5A6571), inkFaint = Color(0xFF98A1A9), line = Color(0xFFD2D7D1),
    inkCard = Color(0xFF13202D), tint = Color(0xFF1F4FBF), up = Color(0xFF1E7F48), down = Color(0xFFBF3A2B),
    steps = Color(0xFF23924F), screen = Color(0xFF2456C8), over = Color(0xFFD23A2E),
)

val DarkColors = AppColors(
    isDark = true,
    ground = Color(0xFF15171A), surface = Color(0xFF1F2226), sunken = Color(0xFF0F1113),
    ink = Color(0xFFECEFF1), inkSoft = Color(0xFF9AA4AE), inkFaint = Color(0xFF5D656E), line = Color(0xFF2E3238),
    inkCard = Color(0xFF262B31), tint = Color(0xFF7FA2F5), up = Color(0xFF4CC27F), down = Color(0xFFF2675A),
    steps = Color(0xFF4CC27F), screen = Color(0xFF6D93F2), over = Color(0xFFF0604F),
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

/** Avatar colors. The server's invite page and the iOS app use the same order. */
object Palette {
    private val light = listOf(0xFFD23A2E, 0xFF2456C8, 0xFFD99A00, 0xFF23924F, 0xFF0B8E9C, 0xFF6E4FE0, 0xFFE0661A, 0xFFD5547C)
    private val dark = listOf(0xFFF0604F, 0xFF6D93F2, 0xFFF4B400, 0xFF4CC27F, 0xFF3EC3CF, 0xFF9F86F7, 0xFFF58A45, 0xFFF184A6)
    val count = light.size

    fun color(index: Int, dark: Boolean): Color {
        val i = ((index % count) + count) % count
        return Color(if (dark) this.dark[i] else light[i])
    }

    @Composable
    @ReadOnlyComposable
    fun color(index: Int): Color = color(index, AppTheme.colors.isDark)

    val avatars = listOf(
        "🦊", "🐢", "🦄", "🐙", "🐼", "🦁", "🐸", "🐧", "🦉", "🐝", "🐬", "🦒",
        "🐨", "🐯", "🦥", "🦦", "🐳", "🦩", "🐌", "🦔", "🐲", "🌵", "🍄", "🔥",
    )
}

// Type

/** Expanded, heavy grotesque: the numerals stamped into iron plates. */
val StampFamily = FontFamily(
    Font(R.font.stamp_heavy, FontWeight.ExtraBold),
    Font(R.font.stamp_black, FontWeight.Black),
)

private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun stamp(size: TextUnit, weight: FontWeight = FontWeight.Black) =
    TextStyle(fontFamily = StampFamily, fontWeight = weight, fontSize = size, lineHeight = size * 1.12, lineHeightStyle = tight)

/** iOS's text styles, in sp, so both apps read at the same size. */
object Type {
    val largeTitle = stamp(32.sp)
    val title = stamp(26.sp)
    val title2 = stamp(21.sp, FontWeight.ExtraBold)
    val title3 = stamp(19.sp, FontWeight.ExtraBold)
    val stampHeadline = stamp(16.sp, FontWeight.ExtraBold)
    val stampFootnote = stamp(13.sp, FontWeight.ExtraBold)
    val stampCaption = stamp(12.sp, FontWeight.ExtraBold)

    val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)
    val subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp)
    val subheadlineStrong = subheadline.copy(fontWeight = FontWeight.SemiBold)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val footnoteStrong = footnote.copy(fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val captionStrong = caption.copy(fontWeight = FontWeight.SemiBold)
    val caption2 = TextStyle(fontSize = 11.sp, lineHeight = 13.sp)
}

@Composable
fun ScreenAndStepsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    // Material components (dialogs, text fields, sheets) take the same chalk and ink.
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.ink, onPrimary = colors.ground, secondary = colors.tint, background = colors.ground,
            onBackground = colors.ink, surface = colors.ground, onSurface = colors.ink, surfaceVariant = colors.sunken,
            onSurfaceVariant = colors.inkSoft, surfaceContainerLow = colors.surface, surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surface, surfaceContainerHighest = colors.sunken, outline = colors.line,
            outlineVariant = colors.line, error = colors.down,
        )
    } else {
        lightColorScheme(
            primary = colors.ink, onPrimary = colors.ground, secondary = colors.tint, background = colors.ground,
            onBackground = colors.ink, surface = colors.ground, onSurface = colors.ink, surfaceVariant = colors.sunken,
            onSurfaceVariant = colors.inkSoft, surfaceContainerLow = colors.surface, surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surface, surfaceContainerHighest = colors.sunken, outline = colors.line,
            outlineVariant = colors.line, error = colors.down,
        )
    }
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
