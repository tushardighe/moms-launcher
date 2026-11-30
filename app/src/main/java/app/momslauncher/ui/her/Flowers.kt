package app.momslauncher.ui.her

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.rememberScale

// Flower geometry from the mockup SVG (viewBox 0 0 24 24): five petals of r=4 and a centre of r=2.6.
private const val VIEWBOX = 24f
private const val PETAL_RADIUS = 4f
private const val CENTRE_RADIUS = 2.6f
private val FlowerCentre = Offset(12f, 12f)
private val PetalCentres = listOf(
    Offset(12f, 6.5f),
    Offset(17.2f, 10.3f),
    Offset(15.2f, 16.4f),
    Offset(8.8f, 16.4f),
    Offset(6.8f, 10.3f),
)

/** Draws one flower whose 24x24 viewBox is mapped onto the square at [topLeft] with side [side]. */
internal fun DrawScope.drawFlower(topLeft: Offset, side: Float, petal: Color, centre: Color) {
    val unit = side / VIEWBOX
    PetalCentres.forEach { drawCircle(petal, PETAL_RADIUS * unit, topLeft + it * unit) }
    drawCircle(centre, CENTRE_RADIUS * unit, topLeft + FlowerCentre * unit)
}

/**
 * The four background flowers of the Landscape and Portrait mockups (same offsets in both), partly
 * off-screen: two bottom-left, one bottom-right, one top-centre. Drawn full-screen (behind the
 * system bars) so they run off the physical edges, sized with the current [rememberScale].
 */
@Composable
internal fun BackgroundFlowers(modifier: Modifier = Modifier) {
    val scale = rememberScale()
    Canvas(modifier.fillMaxSize()) {
        fun px(mockup: Int) = scale.dp(mockup).toPx()
        val w = size.width
        val h = size.height

        // left -70, bottom -80, 300 square
        drawFlower(Offset(px(-70), h + px(80) - px(300)), px(300), LauncherColors.FlowerPetal1, LauncherColors.FlowerCentre1)
        // left 190, bottom -60, 150 square
        drawFlower(Offset(px(190), h + px(60) - px(150)), px(150), LauncherColors.FlowerPetal2, LauncherColors.FlowerCentre2)
        // right -90, bottom -100, 340 square
        drawFlower(Offset(w + px(90) - px(340), h + px(100) - px(340)), px(340), LauncherColors.FlowerPetal3, LauncherColors.FlowerCentre1)
        // left 430, top -70, 170 square
        drawFlower(Offset(px(430), px(-70)), px(170), LauncherColors.FlowerPetal2, LauncherColors.FlowerCentre2)
    }
}
