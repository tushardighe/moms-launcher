package app.momslauncher.ui.her

import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import app.momslauncher.domain.gridShape
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.Scale
import app.momslauncher.ui.theme.rememberScale
import app.momslauncher.ui.theme.textStyle

private const val PRESSED_SCALE = 0.97f
private const val PRESS_ANIMATION_MILLIS = 120

/** Tiles are capped at this height (mockup px) when fewer than four are shown (PRD 6.1). */
private const val MAX_TILE_HEIGHT_FEW = 420
private const val FEW_TILES = 4

private const val TILE_BORDER = 4
private const val TILE_SHADOW_OFFSET = 8

/**
 * Text style for her screens. With [lineHeight] null the line height follows the font metrics, for
 * single lines that have room. Tile labels pass the mockup's line height (1.0 or 1.05) so badges keep
 * their full size; glyphs taller than the line box (Devanagari marks) still draw, as nothing clips them.
 */
internal fun Scale.herText(
    fontPx: Float,
    weight: Int,
    color: Color = LauncherColors.PrimaryText,
    lineHeight: Float? = null,
): TextStyle =
    if (lineHeight != null) {
        textStyle(fontPx, weight, color, lineHeight)
    } else {
        textStyle(fontPx, weight, color).copy(lineHeight = TextUnit.Unspecified, lineHeightStyle = null)
    }

/**
 * Something she can tap: no ripple, scales to 97 percent while pressed and plays the system click
 * sound on tap. A long press does nothing (PRD 6.3): it is swallowed, so lifting afterwards does not tap.
 */
@Composable
internal fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = tween(PRESS_ANIMATION_MILLIS),
        label = "press",
    )
    val view = LocalView.current
    Box(
        modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                hapticFeedbackEnabled = false,
                // A non-null handler makes a held press end here instead of in onClick.
                onLongClick = {},
                onClick = {
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                    onClick()
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * A white tile with the 4 px pink border and the solid 8 px offset shadow. [paddingPx] is the
 * space inside the border. Content is centred.
 */
@Composable
internal fun HerTile(
    onClick: () -> Unit,
    cornerPx: Int,
    paddingPx: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = rememberScale()
    val corner = scale.dp(cornerPx)
    val shape = RoundedCornerShape(corner)
    PressableBox(onClick = onClick, modifier = modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // Solid shadow like CSS `box-shadow: 0 8px 0`: the same rounded rect, shifted down.
                    drawRoundRect(
                        color = LauncherColors.TileBorder,
                        topLeft = Offset(0f, scale.dp(TILE_SHADOW_OFFSET).toPx()),
                        size = size,
                        cornerRadius = CornerRadius(corner.toPx()),
                    )
                }
                .clip(shape)
                .background(LauncherColors.White)
                .border(scale.dp(TILE_BORDER), LauncherColors.TileBorder, shape)
                .padding(scale.dp(TILE_BORDER + paddingPx)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/**
 * The circular tinted badge, [sizePx] across, shrinking (as a circle) only if the tile is too short.
 * Pass `Modifier.weight(1f, fill = false)` from a Column so the label is measured first.
 */
@Composable
internal fun Badge(
    sizePx: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scale = rememberScale()
    Box(
        modifier
            .sizeIn(maxWidth = scale.dp(sizePx), maxHeight = scale.dp(sizePx))
            .aspectRatio(1f)
            .background(tint, CircleShape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Text that shrinks in 5 percent steps down to [minScale] of its size to fit [maxLines] in the
 * available width, then ends in an ellipsis. Never clips.
 */
@Composable
internal fun ShrinkToFitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Center,
    contentAlignment: Alignment = Alignment.Center,
    minScale: Float = 0.8f,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = contentAlignment) {
        val maxWidth = constraints.maxWidth
        val fitted = remember(text, style, maxLines, maxWidth, minScale) {
            if (maxWidth == Constraints.Infinity) return@remember style
            val steps = generateSequence(1f) { it - 0.05f }.takeWhile { it >= minScale - 0.001f }
            steps
                .map { style.copy(fontSize = style.fontSize * it) }
                .firstOrNull { candidate ->
                    !measurer.measure(
                        text = text,
                        style = candidate,
                        overflow = TextOverflow.Clip,
                        softWrap = true,
                        maxLines = maxLines,
                        constraints = Constraints(maxWidth = maxWidth),
                    ).hasVisualOverflow
                }
                ?: style.copy(fontSize = style.fontSize * minScale)
        }
        BasicText(
            text = text,
            style = fitted.copy(textAlign = textAlign),
            overflow = TextOverflow.Ellipsis,
            softWrap = true,
            maxLines = maxLines,
        )
    }
}

/**
 * Lays [items] out with the PRD 6.1 grid-shape table. Tiles stretch to fill their cells; with fewer
 * than four tiles the grid height is capped so each tile is at most 420 px tall, centred vertically.
 */
@Composable
internal fun <T> HerTileGrid(
    items: List<T>,
    gapPx: Int,
    itemKey: (T) -> Any,
    modifier: Modifier = Modifier,
    shapeCount: Int = items.size,
    tile: @Composable (position: Int, item: T, modifier: Modifier) -> Unit,
) {
    if (items.isEmpty()) {
        Spacer(modifier)
        return
    }
    val scale = rememberScale()
    // [shapeCount] lets a part-filled page keep the grid of a full one, so tiles do not change size.
    val shape = gridShape(maxOf(shapeCount, items.size), scale.landscape)
    val gap = scale.dp(gapPx)
    val gridModifier = if (maxOf(shapeCount, items.size) < FEW_TILES) {
        Modifier.fillMaxWidth().heightIn(max = scale.dp(MAX_TILE_HEIGHT_FEW) * shape.rows + gap * (shape.rows - 1))
    } else {
        Modifier.fillMaxSize()
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(gridModifier, verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in 0 until shape.rows) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (column in 0 until shape.columns) {
                        val position = row * shape.columns + column
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        if (position < items.size) {
                            val item = items[position]
                            key(itemKey(item)) { tile(position, item, cell) }
                        } else {
                            Spacer(cell)
                        }
                    }
                }
            }
        }
    }
}

// Icon drawings from the mockup SVGs (24x24 viewBox, dark stroke/fill).

/** YouTube tile fallback when YouTube is not installed: a rounded screen with a play triangle. */
@Composable
internal fun YouTubeFallbackIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.8f * u, join = StrokeJoin.Round)
        drawRoundRect(
            color = LauncherColors.PrimaryText,
            topLeft = Offset(2.5f * u, 5.5f * u),
            size = Size(19f * u, 13f * u),
            cornerRadius = CornerRadius(4f * u),
            style = stroke,
        )
        val triangle = triangle(u, Offset(10f, 9.5f), Offset(10f, 14.5f), Offset(14.5f, 12f))
        drawPath(triangle, LauncherColors.PrimaryText)
        drawPath(triangle, LauncherColors.PrimaryText, style = stroke)
    }
}

/** The play triangle in the YouTube screen's badges. */
@Composable
internal fun PlayIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        drawPath(triangle(u, Offset(9f, 7f), Offset(9f, 17f), Offset(17.5f, 12f)), LauncherColors.PrimaryText)
    }
}

/** The left chevron on the Back pill. */
@Composable
internal fun BackChevron(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(15f * u, 5f * u)
            lineTo(8f * u, 12f * u)
            lineTo(15f * u, 19f * u)
        }
        drawPath(path, color, style = Stroke(width = 3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun triangle(unit: Float, a: Offset, b: Offset, c: Offset): Path = Path().apply {
    moveTo(a.x * unit, a.y * unit)
    lineTo(b.x * unit, b.y * unit)
    lineTo(c.x * unit, c.y * unit)
    close()
}

/** Fraction of a badge taken by its icon: 84 of 140 on home tiles, 52 of 96 on YouTube tiles. */
internal const val HOME_ICON_FRACTION = 84f / 140f
internal const val PLAY_ICON_FRACTION = 52f / 96f
