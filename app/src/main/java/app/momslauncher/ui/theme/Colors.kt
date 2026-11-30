package app.momslauncher.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.momslauncher.data.AccentColour

/** Colour tokens from PRD section 8 and the mockups. */
object LauncherColors {
    val GroundHer = Color(0xFFFFF0F5)
    val GroundAdmin = Color(0xFFFFF7FA)
    val PrimaryText = Color(0xFF3D1029)
    val SecondaryTextHer = Color(0xFF5C2A44)
    val SecondaryTextAdmin = Color(0xFF6B3A52)
    val White = Color(0xFFFFFFFF)

    val AccentRose = Color(0xFFA8245F)
    val AccentPlum = Color(0xFF6E2A7F)
    val AccentLavender = Color(0xFF5B4A9E)

    /** Tile border and its solid offset shadow. */
    val TileBorder = Color(0xFFF3A9C4)
    val AdminCardBorder = Color(0xFFF3C6D6)

    /** Admin sidebar fill (same as primary text) and its muted text / borders. */
    val AdminSidebar = Color(0xFF3D1029)
    val AdminSidebarMuted = Color(0xFFF6CFDD)
    val AdminSidebarBorder = Color(0xFF8A4A6B)
    val AdminSoftPink = Color(0xFFFCE4EC)

    /** Badge tints, cycled by tile position: index % size. */
    val BadgeTints = listOf(
        Color(0xFFFCD3E1),
        Color(0xFFFFE0CC),
        Color(0xFFE8DBFA),
        Color(0xFFD6F0E0),
        Color(0xFFFFEFC2),
        Color(0xFFD8EAFB),
    )

    fun badgeTint(position: Int): Color = BadgeTints[Math.floorMod(position, BadgeTints.size)]

    val FlowerPetalAdmin = Color(0xFFEE7FA8)
    val FlowerCentreAdmin = Color(0xFFFFD166)

    /** Background flowers (mockup order): petal / centre pairs. */
    val FlowerPetal1 = Color(0xFFF9BFD3)
    val FlowerPetal2 = Color(0xFFFBD3E0)
    val FlowerPetal3 = Color(0xFFF7B3CB)
    val FlowerCentre1 = Color(0xFFFFD98A)
    val FlowerCentre2 = Color(0xFFFFE3A6)
}

fun accentColor(colour: AccentColour): Color =
    when (colour) {
        AccentColour.Rose -> LauncherColors.AccentRose
        AccentColour.Plum -> LauncherColors.AccentPlum
        AccentColour.Lavender -> LauncherColors.AccentLavender
    }

/** The accent chosen in Appearance (greeting, clock, Back button). Provided by [MomsLauncherTheme]. */
val LocalAccent = staticCompositionLocalOf { LauncherColors.AccentRose }
