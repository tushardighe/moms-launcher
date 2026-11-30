package app.momslauncher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import app.momslauncher.R

private fun nunito(weight: Int) = Font(
    R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/**
 * Nunito from the bundled variable font. Use FontWeight(600), (800) or (900) as the mockups do;
 * 400 and 700 exist for incidental Material text. Devanagari falls back to the system font.
 */
val Nunito: FontFamily = FontFamily(
    nunito(400),
    nunito(600),
    nunito(700),
    nunito(800),
    nunito(900),
)

/**
 * A text style in mockup px: `fontPx` and `lineHeight` (a multiple of the font size, as in the
 * mockup CSS) are scaled with [Scale.sp], so text keeps a fixed size whatever the system font scale.
 */
fun Scale.textStyle(
    fontPx: Float,
    weight: Int,
    color: Color = LauncherColors.PrimaryText,
    lineHeight: Float = 1.15f,
): TextStyle = TextStyle(
    fontFamily = Nunito,
    fontWeight = FontWeight(weight),
    fontSize = sp(fontPx),
    lineHeight = sp(fontPx * lineHeight),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
    color = color,
)

/** Material typography with every style in Nunito, for Material components used in admin. */
internal fun nunitoTypography(): Typography {
    val base = Typography()
    fun TextStyle.n() = copy(fontFamily = Nunito)
    return Typography(
        displayLarge = base.displayLarge.n(),
        displayMedium = base.displayMedium.n(),
        displaySmall = base.displaySmall.n(),
        headlineLarge = base.headlineLarge.n(),
        headlineMedium = base.headlineMedium.n(),
        headlineSmall = base.headlineSmall.n(),
        titleLarge = base.titleLarge.n(),
        titleMedium = base.titleMedium.n(),
        titleSmall = base.titleSmall.n(),
        bodyLarge = base.bodyLarge.n(),
        bodyMedium = base.bodyMedium.n(),
        bodySmall = base.bodySmall.n(),
        labelLarge = base.labelLarge.n(),
        labelMedium = base.labelMedium.n(),
        labelSmall = base.labelSmall.n(),
    )
}
