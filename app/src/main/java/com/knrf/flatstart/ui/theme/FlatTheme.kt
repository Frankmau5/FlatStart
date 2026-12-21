package com.knrf.flatstart.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.knrf.flatstart.R
import com.knrf.flatstart.data.LauncherSettings

data class Accent(val name: String, val argb: Long)

/** The 20 Windows Phone 8.1 accent colors. */
val FlatAccents = listOf(
    Accent("lime", 0xFFA4C400), Accent("green", 0xFF60A917), Accent("emerald", 0xFF008A00),
    Accent("teal", 0xFF00ABA9), Accent("cyan", 0xFF1BA1E2), Accent("cobalt", 0xFF0050EF),
    Accent("indigo", 0xFF6A00FF), Accent("violet", 0xFFAA00FF), Accent("pink", 0xFFF472D0),
    Accent("magenta", 0xFFD80073), Accent("crimson", 0xFFA20025), Accent("red", 0xFFE51400),
    Accent("orange", 0xFFFA6800), Accent("amber", 0xFFF0A30A), Accent("yellow", 0xFFE3C800),
    Accent("brown", 0xFF825A2C), Accent("olive", 0xFF6D8764), Accent("steel", 0xFF647687),
    Accent("mauve", 0xFF76608A), Accent("taupe", 0xFF87794E),
)

fun accentName(argb: Long) = FlatAccents.firstOrNull { it.argb == argb }?.name ?: "custom"

/** Selawik: Microsoft's open-source (OFL) Segoe UI stand-in. */
val Selawik = FontFamily(
    Font(R.font.selawik_light, FontWeight.Light),
    Font(R.font.selawik_semilight, FontWeight(350)),
    Font(R.font.selawik_regular, FontWeight.Normal),
    Font(R.font.selawik_semibold, FontWeight.SemiBold),
)

val SemiLight = FontWeight(350)

@Immutable
data class FlatColors(
    val accent: Color,
    val bg: Color,
    val fg: Color,
    val subtle: Color,
    val panel: Color,
    val dark: Boolean,
) {
    val tileText: Color get() = Color.White
}

val LocalFlat = staticCompositionLocalOf {
    FlatColors(Color(0xFF0050EF), Color.Black, Color.White, Color(0xFF8A8A8A), Color(0xFF1F1F1F), true)
}

object Flat {
    val colors: FlatColors
        @Composable @ReadOnlyComposable get() = LocalFlat.current
}

@Composable
fun FlatTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val colors = remember(settings.accent, settings.dark) {
        val accent = Color(settings.accent)
        if (settings.dark) FlatColors(accent, Color.Black, Color.White, Color(0xFF8A8A8A), Color(0xFF1F1F1F), true)
        else FlatColors(accent, Color.White, Color.Black, Color(0xFF6B6B6B), Color(0xFFE6E6E6), false)
    }
    CompositionLocalProvider(
        LocalFlat provides colors,
        LocalContentColor provides colors.fg,
        LocalTextStyle provides TextStyle(fontFamily = Selawik, color = colors.fg, fontSize = 16.sp),
        content = content,
    )
}
