package app.momslauncher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.momslauncher.data.TextSize

/**
 * Converts mockup px (PRD 5) to real sizes: `factor = min(width, height) / 890` of the area the
 * screens are drawn in. [sp] gives a fixed size because [MomsLauncherTheme] pins fontScale to 1,
 * so `1.sp == 1.dp` everywhere inside the app.
 */
@Immutable
data class Scale(val factor: Float, val landscape: Boolean) {
    fun dp(px: Float): Dp = (px * factor).dp
    fun dp(px: Int): Dp = dp(px.toFloat())
    fun sp(px: Float): TextUnit = (px * factor).sp
    fun sp(px: Int): TextUnit = sp(px.toFloat())

    companion object {
        const val MOCKUP_SHORT_SIDE = 890f

        fun of(width: Dp, height: Dp): Scale = Scale(
            factor = minOf(width.value, height.value) / MOCKUP_SHORT_SIDE,
            landscape = width > height,
        )
    }
}

/** Provided by the activity host from the size of the drawable area (inside system-bar insets). */
val LocalScale = staticCompositionLocalOf { Scale(factor = 1f, landscape = true) }

@Composable
@ReadOnlyComposable
fun rememberScale(): Scale = LocalScale.current

/** Tile label size in mockup px for the Appearance text size (PRD 7.5). */
val TextSize.labelPx: Float
    get() = when (this) {
        TextSize.Large -> 44f
        TextSize.ExtraLarge -> 52f
    }
