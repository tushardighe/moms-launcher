package app.momslauncher.ui.her

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.momslauncher.HomeTile
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.labelPx
import app.momslauncher.ui.theme.rememberScale

/** Her home screen (PRD 6.1): header, then YouTube and up to five app tiles. */
@Composable
fun HerHomeScreen(state: LauncherUiState, vm: LauncherViewModel) {
    val scale = rememberScale()
    val labelStyle = scale.herText(state.config.appearance.textSize.labelPx, 900, lineHeight = 1f)

    HerScreenFrame(state, onAdminHeld = vm::openAdmin) {
        HerTileGrid(
            items = state.homeTiles,
            gapPx = 30,
            itemKey = { it.key },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { position, tile, cellModifier ->
            HerTile(
                onClick = {
                    when (tile) {
                        is HomeTile.YouTube -> vm.onHomeTileYouTube()
                        is HomeTile.App -> vm.onAppTile(tile.packageName)
                    }
                },
                cornerPx = 40,
                // The mockup's home tile has no inner padding; a few px keep the label off the border.
                paddingPx = 4,
                modifier = cellModifier,
            ) {
                Badge(
                    sizePx = 140,
                    tint = LauncherColors.badgeTint(position),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    val iconModifier = Modifier.fillMaxSize(HOME_ICON_FRACTION)
                    val icon = when (tile) {
                        is HomeTile.YouTube -> tile.icon
                        is HomeTile.App -> tile.icon
                    }
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            modifier = iconModifier,
                            filterQuality = FilterQuality.High,
                        )
                    } else {
                        YouTubeFallbackIcon(iconModifier)
                    }
                }
                Spacer(Modifier.height(scale.dp(22)))
                ShrinkToFitText(text = tile.label, style = labelStyle, maxLines = 1)
            }
        }

        if (state.showSetupHint) {
            Spacer(Modifier.height(scale.dp(30)))
            BasicText(
                text = stringResource(R.string.her_setup_hint),
                style = scale.herText(30f, 600, LauncherColors.SecondaryTextHer).copy(textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
