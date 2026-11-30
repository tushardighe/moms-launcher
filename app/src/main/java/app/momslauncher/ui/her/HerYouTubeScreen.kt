package app.momslauncher.ui.her

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import app.momslauncher.HomeTile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalAccent
import app.momslauncher.ui.theme.labelPx
import app.momslauncher.ui.theme.rememberScale

/** Her YouTube screen (PRD 6.2): Back pill and title, then the configured channel/playlist tiles. */
@Composable
fun HerYouTubeScreen(state: LauncherUiState, vm: LauncherViewModel) {
    val scale = rememberScale()
    val labelStyle = scale.herText(state.config.appearance.textSize.labelPx, 900, lineHeight = 1.05f)

    HerScreenFrame(state, onAdminHeld = vm::openAdmin) {
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(scale.dp(26))) {
            // More than six tiles are shown six to a page, with big Previous and More buttons: in a
            // row under the tiles in portrait, and at either side of them in landscape, where height
            // is too scarce for another row.
            val tiles = state.youtubeTiles
            val pageCount = (tiles.size + TILES_PER_PAGE - 1) / TILES_PER_PAGE
            var requestedPage by rememberSaveable { mutableIntStateOf(0) }
            val page = requestedPage.coerceIn(0, maxOf(pageCount - 1, 0))
            val paged = pageCount > 1
            val pageNumber: @Composable () -> Unit = {
                BasicText(
                    text = stringResource(R.string.her_page, page + 1, pageCount),
                    style = scale.herText(40f, 900),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = scale.dp(20)),
                )
            }
            val goPrevious = { if (vm.tryTap()) requestedPage = page - 1 }
            val goMore = { if (vm.tryTap()) requestedPage = page + 1 }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(scale.dp(28)),
            ) {
                BackPill(onClick = vm::goHome)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (paged && scale.landscape) pageNumber()
                }
                OpenYouTubePill(
                    icon = (state.homeTiles.firstOrNull() as? HomeTile.YouTube)?.icon,
                    onClick = vm::onOpenYouTube,
                )
            }

            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(scale.dp(26))) {
            if (paged && scale.landscape) {
                SidePageButton(stringResource(R.string.her_previous), forward = false, shown = page > 0, onClick = goPrevious)
            }
            HerTileGrid(
                items = if (paged) tiles.drop(page * TILES_PER_PAGE).take(TILES_PER_PAGE) else tiles,
                gapPx = 26,
                itemKey = { it.id },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shapeCount = if (paged) TILES_PER_PAGE else tiles.size,
            ) { position, tile, cellModifier ->
                HerTile(
                    onClick = { vm.onYouTubeTile(tile.id) },
                    cornerPx = 36,
                    paddingPx = 12,
                    modifier = cellModifier,
                ) {
                    val image = tile.image
                    if (image != null) {
                        TilePicture(image, tint = LauncherColors.badgeTint(position), modifier = Modifier.weight(1f).fillMaxWidth())
                    } else {
                        // Tints cycle by tile position (PRD 8), as on the home screen.
                        Badge(sizePx = 96, tint = LauncherColors.badgeTint(position), modifier = Modifier.weight(1f, fill = false)) {
                            PlayIcon(Modifier.fillMaxSize(PLAY_ICON_FRACTION))
                        }
                    }
                    // Labels are shown exactly as typed; an empty one leaves just the picture or badge.
                    if (tile.label.isNotEmpty()) {
                        Spacer(Modifier.height(scale.dp(if (image != null) 10 else 16)))
                        ShrinkToFitText(text = tile.label, style = labelStyle, maxLines = 2)
                        if (image != null) Spacer(Modifier.height(scale.dp(4)))
                    }
                }
            }
            if (paged && scale.landscape) {
                SidePageButton(stringResource(R.string.her_more), forward = true, shown = page < pageCount - 1, onClick = goMore)
            }
            }

            if (paged && !scale.landscape) {
                Row(
                    Modifier.fillMaxWidth().height(scale.dp(104)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (page > 0) PagePill(stringResource(R.string.her_previous), forward = false, onClick = goPrevious)
                    }
                    pageNumber()
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (page < pageCount - 1) PagePill(stringResource(R.string.her_more), forward = true, onClick = goMore)
                    }
                }
            }
        }
    }
}

/**
 * Landscape page button: a tall accent bar beside the tiles with a large chevron above one word.
 * When not [shown] (first or last page) it leaves its space empty, so the tiles do not move.
 */
@Composable
private fun SidePageButton(text: String, forward: Boolean, shown: Boolean, onClick: () -> Unit) {
    val scale = rememberScale()
    val size = Modifier.width(scale.dp(150)).fillMaxHeight().padding(bottom = scale.dp(8))
    if (!shown) {
        Spacer(size)
        return
    }
    PressableBox(onClick = onClick, modifier = size) {
        Column(
            Modifier
                .fillMaxSize()
                .background(LocalAccent.current, RoundedCornerShape(scale.dp(36)))
                .padding(horizontal = scale.dp(8)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(scale.dp(10), Alignment.CenterVertically),
        ) {
            val chevron = Modifier.size(scale.dp(72))
            BackChevron(LauncherColors.White, if (forward) chevron.graphicsLayer { scaleX = -1f } else chevron)
            ShrinkToFitText(text = text, style = scale.herText(30f, 900, LauncherColors.White), minScale = 0.6f)
        }
    }
}

/** Accent pill for moving between pages of tiles: a chevron pointing the way, and one word. */
@Composable
private fun PagePill(text: String, forward: Boolean, onClick: () -> Unit) {
    val scale = rememberScale()
    PressableBox(onClick = onClick, modifier = Modifier.height(scale.dp(104))) {
        Row(
            Modifier
                .fillMaxHeight()
                .background(LocalAccent.current, RoundedCornerShape(scale.dp(52)))
                .padding(start = scale.dp(if (forward) 44 else 30), end = scale.dp(if (forward) 30 else 44)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val chevron = Modifier.size(scale.dp(52))
            if (!forward) {
                BackChevron(LauncherColors.White, chevron)
                Spacer(Modifier.width(scale.dp(14)))
            }
            BasicText(
                text = text,
                style = scale.herText(44f, 900, LauncherColors.White),
                maxLines = 1,
                softWrap = false,
            )
            if (forward) {
                Spacer(Modifier.width(scale.dp(14)))
                BackChevron(LauncherColors.White, chevron.graphicsLayer { scaleX = -1f })
            }
        }
    }
}

private const val TILES_PER_PAGE = 6

/**
 * The picture on a YouTube tile, with rounded corners that follow the tile's. A wide picture (a video
 * thumbnail) fills the space and is cropped at the edges; a squarish one (a channel's logo) is shown
 * whole on the tile's tint.
 */
@Composable
private fun TilePicture(image: ImageBitmap, tint: Color, modifier: Modifier = Modifier) {
    val scale = rememberScale()
    val wide = image.width >= image.height * WIDE_PICTURE_RATIO
    val shape = RoundedCornerShape(scale.dp(22))
    BoxWithConstraints(modifier.clip(shape).background(tint), contentAlignment = Alignment.Center) {
        if (wide) {
            // Fill the space only when little of the picture is lost; otherwise show all of it.
            val space = maxWidth / maxHeight
            val picture = image.width.toFloat() / image.height
            val kept = minOf(space, picture) / maxOf(space, picture)
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = if (kept >= MIN_KEPT_WHEN_CROPPED) ContentScale.Crop else ContentScale.Fit,
            )
        } else {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(scale.dp(10))
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * White pill at the right of the top row, as tall as Back: opens the YouTube app itself, for
 * anything that is not on a tile.
 */
@Composable
private fun OpenYouTubePill(icon: ImageBitmap?, onClick: () -> Unit) {
    val scale = rememberScale()
    val shape = RoundedCornerShape(scale.dp(52))
    PressableBox(onClick = onClick, modifier = Modifier.height(scale.dp(104))) {
        Row(
            Modifier
                .fillMaxHeight()
                .background(LauncherColors.White, shape)
                .border(scale.dp(4), LauncherColors.TileBorder, shape)
                .padding(start = scale.dp(if (icon != null) 26 else 40), end = scale.dp(40)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(scale.dp(60)))
                Spacer(Modifier.width(scale.dp(16)))
            }
            BasicText(
                text = stringResource(R.string.her_open_youtube),
                style = scale.herText(40f, 900),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private const val WIDE_PICTURE_RATIO = 1.3f
private const val MIN_KEPT_WHEN_CROPPED = 0.85f

/** Accent pill, 104 px tall, with a white chevron and "Back"; returns to her home screen. */
@Composable
private fun BackPill(onClick: () -> Unit) {
    val scale = rememberScale()
    PressableBox(onClick = onClick, modifier = Modifier.height(scale.dp(104))) {
        Row(
            Modifier
                .fillMaxHeight()
                .background(LocalAccent.current, RoundedCornerShape(scale.dp(52)))
                .padding(start = scale.dp(30), end = scale.dp(44)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackChevron(LauncherColors.White, Modifier.size(scale.dp(52)))
            Spacer(Modifier.width(scale.dp(14)))
            BasicText(
                text = stringResource(R.string.her_back),
                style = scale.herText(44f, 900, LauncherColors.White),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
