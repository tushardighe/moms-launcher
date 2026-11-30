package app.momslauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.momslauncher.data.AccentColour

/**
 * App theme: provides [LocalAccent], Nunito Material typography, and a density whose fontScale is
 * 1 so text sizes never follow the system font-size setting (the layout is designed in fixed px).
 */
@Composable
fun MomsLauncherTheme(accent: AccentColour, content: @Composable () -> Unit) {
    val accentColor = accentColor(accent)
    val density = LocalDensity.current
    val fixedDensity = remember(density.density) { Density(density.density, fontScale = 1f) }
    val colorScheme = remember(accentColor) {
        lightColorScheme(
            primary = accentColor,
            onPrimary = LauncherColors.White,
            secondary = accentColor,
            onSecondary = LauncherColors.White,
            background = LauncherColors.GroundAdmin,
            onBackground = LauncherColors.PrimaryText,
            surface = LauncherColors.White,
            onSurface = LauncherColors.PrimaryText,
            surfaceVariant = LauncherColors.AdminSoftPink,
            onSurfaceVariant = LauncherColors.SecondaryTextAdmin,
            outline = LauncherColors.AdminCardBorder,
            outlineVariant = LauncherColors.AdminCardBorder,
        )
    }
    val typography = remember { nunitoTypography() }

    CompositionLocalProvider(
        LocalDensity provides fixedDensity,
        LocalAccent provides accentColor,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}
