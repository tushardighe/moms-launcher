package app.momslauncher.ui.admin

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.YouTubeRow
import app.momslauncher.data.YouTubeType
import app.momslauncher.domain.InvalidReason
import app.momslauncher.domain.LinkResult
import app.momslauncher.domain.YouTubeLinks
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale

/** PRD 7.4: up to six channel or playlist tiles for her YouTube screen. */
@Composable
internal fun YouTubeTilesSection(state: LauncherUiState, vm: LauncherViewModel) {
    val s = LocalScale.current
    // The row just added gets keyboard focus on its label once it arrives from storage.
    var focusNewId by rememberSaveable { mutableStateOf<String?>(null) }
    val rows = state.youtubeRows

    if (state.remoteManaged) {
        // Her tiles carry the label actually shown, which is YouTube's title when the sheet gives none.
        ManagedYouTubeTiles(rows, state.youtubeTiles.associate { it.id to it.label }, vm)
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
    ) {
        SectionHeader(
            title = stringResource(R.string.admin_section_youtube_tiles),
            subtitle = stringResource(R.string.admin_yt_subtitle),
        )
        Column(verticalArrangement = Arrangement.spacedBy(s.dp(12))) {
            rows.forEachIndexed { index, row ->
                key(row.entry.id) {
                    YouTubeRowCard(
                        row = row,
                        index = index,
                        count = rows.size,
                        vm = vm,
                        focusLabel = focusNewId == row.entry.id,
                        onLabelFocused = { focusNewId = null },
                    )
                }
            }
            if (rows.isEmpty()) {
                AdminText(
                    stringResource(R.string.admin_yt_none),
                    19f,
                    600,
                    color = LauncherColors.SecondaryTextAdmin,
                    lineHeight = 1.3f,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.dp(20)),
        ) {
            AdminButton(
                onClick = { focusNewId = vm.addYouTubeTile() },
                modifier = Modifier.height(s.dp(60)),
                shape = RoundedCornerShape(s.dp(30)),
                fill = AdminAccent,
                enabled = state.canAddYouTubeTile,
            ) {
                AdminText(
                    stringResource(R.string.admin_yt_add),
                    22f,
                    900,
                    color = LauncherColors.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = s.dp(32)),
                )
            }
            AdminText(
                stringResource(R.string.admin_yt_helper),
                19f,
                600,
                color = LauncherColors.SecondaryTextAdmin,
                lineHeight = 1.3f,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Her YouTube tiles while they follow the remote sheet: shown and testable, not editable. */
@Composable
private fun ManagedYouTubeTiles(rows: List<YouTubeRow>, shownLabels: Map<String, String>, vm: LauncherViewModel) {
    val s = LocalScale.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
    ) {
        SectionHeader(
            title = stringResource(R.string.admin_section_youtube_tiles),
            subtitle = stringResource(R.string.admin_yt_subtitle),
        )
        ManagedBanner()
        Column(verticalArrangement = Arrangement.spacedBy(s.dp(12))) {
            rows.forEach { row ->
                val entry = row.entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adminCard(s, radiusPx = 18)
                        .padding(horizontal = s.dp(16), vertical = s.dp(12)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(s.dp(4))) {
                        AdminText(entry.label.ifBlank { shownLabels[entry.id].orEmpty() }, 22f, 900, maxLines = 1)
                        AdminText(
                            stringResource(entry.type.label) + " · " + entry.url.removePrefix("https://www."),
                            17f,
                            600,
                            color = LauncherColors.SecondaryTextAdmin,
                            maxLines = 1,
                        )
                    }
                    AdminButton(
                        onClick = { vm.testYouTubeTile(entry.id) },
                        modifier = Modifier.width(s.dp(84)).height(s.dp(54)),
                        shape = RoundedCornerShape(s.dp(14)),
                        borderColor = AdminAccent,
                        enabled = row.link is LinkResult.Valid,
                    ) {
                        AdminText(stringResource(R.string.admin_yt_test), 19f, 900, color = AdminAccent, maxLines = 1)
                    }
                }
            }
            if (rows.isEmpty()) {
                AdminText(
                    stringResource(R.string.admin_yt_none),
                    19f,
                    600,
                    color = LauncherColors.SecondaryTextAdmin,
                    lineHeight = 1.3f,
                )
            }
        }
    }
}

@Composable
private fun YouTubeRowCard(
    row: YouTubeRow,
    index: Int,
    count: Int,
    vm: LauncherViewModel,
    focusLabel: Boolean,
    onLabelFocused: () -> Unit,
) {
    val s = LocalScale.current
    val entry = row.entry
    val id = entry.id
    val labelState = rememberTextFieldState(entry.label)
    val urlState = rememberTextFieldState(entry.url)
    var urlFocused by remember { mutableStateOf(false) }
    val labelFocus = remember { FocusRequester() }

    val urlText = urlState.text.toString()
    // Validated locally so the message follows the typing without waiting for storage.
    val link = remember(entry.type, urlText) { YouTubeLinks.parse(entry.type, urlText) }

    val latestType by rememberUpdatedState(entry.type)
    // Normalize on save (PRD 7.4): show the normalized link and store it.
    fun commitLink(type: YouTubeType = latestType) {
        val result = YouTubeLinks.parse(type, urlState.text.toString())
        if (result is LinkResult.Valid && result.normalizedUrl != urlState.text.toString()) {
            urlState.setTextAndPlaceCursorAtEnd(result.normalizedUrl)
        }
        vm.commitYouTubeLink(id)
    }

    // Leaving the section or admin while the link field is focused still saves the normalized form.
    DisposableEffect(id) { onDispose { vm.commitYouTubeLink(id) } }
    LaunchedEffect(focusLabel) {
        if (focusLabel) {
            labelFocus.requestFocus()
            onLabelFocused()
        }
    }

    val labelWidth = if (s.landscape) 200 else 150
    val switchWidth = if (s.landscape) 300 else 252

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .adminCard(s, radiusPx = 18)
            .padding(horizontal = s.dp(12), vertical = s.dp(13)),
        verticalArrangement = Arrangement.spacedBy(s.dp(10)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(s.dp(54)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
        ) {
            AdminTextField(
                state = labelState,
                placeholder = stringResource(R.string.admin_yt_label_placeholder),
                fontPx = 21f,
                weight = 800,
                modifier = Modifier.width(s.dp(labelWidth)).fillMaxHeight(),
                accessibilityLabel = stringResource(R.string.admin_yt_label_cd),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                syncValue = entry.label,
                focusRequester = labelFocus,
                onTextChange = { vm.updateYouTubeTile(id, label = it) },
            )
            TypeSwitch(
                selected = entry.type,
                onSelect = { type ->
                    if (type != entry.type) {
                        vm.updateYouTubeTile(id, type = type)
                        commitLink(type)
                    }
                },
                modifier = Modifier.width(s.dp(switchWidth)).fillMaxHeight(),
            )
            AdminTextField(
                state = urlState,
                placeholder = stringResource(
                    when (entry.type) {
                        YouTubeType.Channel -> R.string.admin_yt_link_placeholder_channel
                        YouTubeType.Playlist -> R.string.admin_yt_link_placeholder_playlist
                        YouTubeType.Video -> R.string.admin_yt_link_placeholder_video
                    },
                ),
                fontPx = 19f,
                weight = 600,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                accessibilityLabel = stringResource(R.string.admin_yt_link_cd),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                syncValue = entry.url,
                onFocusChange = { focused ->
                    urlFocused = focused
                    if (!focused) commitLink()
                },
                onTextChange = { vm.updateYouTubeTile(id, url = it) },
            )
            AdminButton(
                onClick = {
                    commitLink()
                    vm.testYouTubeTile(id)
                },
                modifier = Modifier.width(s.dp(84)).fillMaxHeight(),
                shape = RoundedCornerShape(s.dp(14)),
                borderColor = AdminAccent,
                enabled = link is LinkResult.Valid,
            ) {
                AdminText(stringResource(R.string.admin_yt_test), 19f, 900, color = AdminAccent, maxLines = 1)
            }
            SquareIconButton(
                icon = AdminIcons.Close,
                tint = AdminAccent,
                accessibilityLabel = stringResource(R.string.admin_yt_remove_cd),
                onClick = { vm.removeYouTubeTile(id) },
                widthPx = 52,
                heightPx = 54,
                iconPx = 24,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
        ) {
            Row(
                modifier = Modifier.width(s.dp(labelWidth)),
                horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
            ) {
                ReorderButtons(index, count) { vm.moveYouTubeTile(id, it) }
            }
            val message = linkMessage(entry.type, urlText, link, editing = urlFocused)
            AdminText(
                stringResource(message.text),
                18f,
                if (message.isError) 800 else 600,
                color = if (message.isError) AdminAccent else LauncherColors.SecondaryTextAdmin,
                lineHeight = 1.3f,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TypeSwitch(selected: YouTubeType, onSelect: (YouTubeType) -> Unit, modifier: Modifier) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(14))
    Row(
        modifier = modifier
            .clip(shape)
            .border(s.dp(2), AdminAccent, shape)
            .selectableGroup(),
    ) {
        YouTubeType.entries.forEach { type ->
            val label = type.label
            val isSelected = type == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (isSelected) AdminAccent else LauncherColors.White)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(type) }),
                contentAlignment = Alignment.Center,
            ) {
                AdminText(
                    stringResource(label),
                    if (s.landscape) 18f else 16f,
                    900,
                    color = if (isSelected) LauncherColors.White else AdminAccent,
                    maxLines = 1,
                )
            }
        }
    }
}

private class LinkMessage(@param:StringRes val text: Int, val isError: Boolean)

/**
 * The one line under a row. Errors wait until the admin leaves the field, so a half-typed link
 * is not flagged; while typing, the hint for the chosen type is shown instead.
 */
private fun linkMessage(type: YouTubeType, url: String, link: LinkResult, editing: Boolean): LinkMessage {
    val hint = LinkMessage(
        when (type) {
            YouTubeType.Channel -> R.string.admin_yt_hint_channel
            YouTubeType.Playlist -> R.string.admin_yt_hint_playlist
            YouTubeType.Video -> R.string.admin_yt_hint_video
        },
        isError = false,
    )
    return when (link) {
        LinkResult.Empty -> hint
        is LinkResult.Valid -> LinkMessage(
            when {
                type == YouTubeType.Channel -> R.string.admin_yt_ok_channel
                type == YouTubeType.Video -> R.string.admin_yt_ok_video
                link.autoplays -> R.string.admin_yt_ok_playlist_autoplay
                else -> R.string.admin_yt_ok_playlist_page
            },
            isError = false,
        )
        is LinkResult.Invalid -> if (editing) {
            hint
        } else {
            LinkMessage(
                when (link.reason) {
                    InvalidReason.NotYouTube -> R.string.admin_yt_error_not_youtube
                    InvalidReason.WrongType -> when (YouTubeLinks.detectType(url)) {
                        YouTubeType.Channel -> R.string.admin_yt_error_is_channel
                        YouTubeType.Playlist -> R.string.admin_yt_error_is_playlist
                        else -> R.string.admin_yt_error_is_video
                    }
                    InvalidReason.Unsupported -> when (type) {
                        YouTubeType.Channel -> R.string.admin_yt_error_channel_form
                        YouTubeType.Playlist -> R.string.admin_yt_error_playlist_form
                        YouTubeType.Video -> R.string.admin_yt_error_video_form
                    }
                },
                isError = true,
            )
        }
    }
}

@get:StringRes
private val YouTubeType.label: Int
    get() = when (this) {
        YouTubeType.Channel -> R.string.admin_yt_channel
        YouTubeType.Playlist -> R.string.admin_yt_playlist
        YouTubeType.Video -> R.string.admin_yt_video
    }
