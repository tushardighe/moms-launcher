package app.momslauncher.ui.admin

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale

internal enum class AdminSection(@param:StringRes val label: Int) {
    HomeTiles(R.string.admin_section_home_tiles),
    YouTubeTiles(R.string.admin_section_youtube_tiles),
    Appearance(R.string.admin_section_appearance),
    QuickLaunch(R.string.admin_section_quick_launch),
    Remote(R.string.admin_section_remote),
}

/**
 * The hidden admin area (PRD 7). Landscape: 280 px sidebar plus content. Portrait: the sidebar
 * becomes a top bar with four tabs. Everything saves immediately through [vm].
 */
@Composable
fun AdminScreen(state: LauncherUiState, vm: LauncherViewModel) {
    // The host measures Scale without the keyboard and pads for it, so sizes stay put while typing.
    val scale = LocalScale.current
    val focusManager = LocalFocusManager.current
    var section by rememberSaveable { mutableStateOf(AdminSection.HomeTiles) }
    var allAppsOpen by rememberSaveable { mutableStateOf(false) }

    // Takes priority over the host's handler, which closes admin.
    BackHandler(enabled = section == AdminSection.QuickLaunch && allAppsOpen) { allAppsOpen = false }

    val pick: (AdminSection) -> Unit = {
        focusManager.clearFocus()
        section = it
        allAppsOpen = false
    }
    val back: () -> Unit = {
        focusManager.clearFocus()
        vm.closeAdmin()
    }

    // Movable so rotating (Row <-> Column) keeps the content's remembered state: search text, an
    // open rename field, focus and scroll positions.
    val currentState by rememberUpdatedState(state)
    val content = remember(vm) {
        movableContentOf { modifier: Modifier ->
            AdminContent(
                state = currentState,
                vm = vm,
                section = section,
                allAppsOpen = allAppsOpen,
                onAllAppsOpenChange = { allAppsOpen = it },
                modifier = modifier,
            )
        }
    }
    if (scale.landscape) {
        Row(Modifier.fillMaxSize()) {
            Sidebar(selected = section, onPick = pick, onBack = back)
            content(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            TopTabs(selected = section, onPick = pick, onBack = back)
            content(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun AdminContent(
    state: LauncherUiState,
    vm: LauncherViewModel,
    section: AdminSection,
    allAppsOpen: Boolean,
    onAllAppsOpenChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val s = LocalScale.current
    Box(modifier.padding(horizontal = s.dp(40), vertical = s.dp(36))) {
        when (section) {
            AdminSection.HomeTiles -> HomeTilesSection(state, vm)
            AdminSection.YouTubeTiles -> YouTubeTilesSection(state, vm)
            AdminSection.Appearance -> AppearanceSection(state, vm)
            AdminSection.Remote -> RemoteSection(state, vm)
            AdminSection.QuickLaunch ->
                if (allAppsOpen) {
                    AllAppsPage(state, vm, onBack = { onAllAppsOpenChange(false) })
                } else {
                    QuickLaunchSection(state, vm, onAllApps = { onAllAppsOpenChange(true) })
                }
        }
    }
}

@Composable
private fun Sidebar(selected: AdminSection, onPick: (AdminSection) -> Unit, onBack: () -> Unit) {
    val s = LocalScale.current
    BoxWithConstraints(
        Modifier
            .width(s.dp(280))
            .fillMaxHeight()
            .background(LauncherColors.AdminSidebar),
    ) {
        val fullHeight = maxHeight
        // Scrolls only when the keyboard leaves too little height; otherwise Back sits at the bottom.
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = fullHeight)
                .padding(start = s.dp(20), end = s.dp(20), top = s.dp(36), bottom = s.dp(28)),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(s.dp(10)),
            ) {
                AdminText(
                    stringResource(R.string.admin_title),
                    34f,
                    900,
                    color = LauncherColors.White,
                    modifier = Modifier.padding(start = s.dp(16), end = s.dp(16), bottom = s.dp(18)),
                )
                AdminSection.entries.forEach { section ->
                    SectionTab(
                        section = section,
                        selected = section == selected,
                        onClick = { onPick(section) },
                        modifier = Modifier.fillMaxWidth(),
                        fontPx = 24f,
                        textAlign = TextAlign.Start,
                    )
                }
            }
            BackToHerButton(onBack, Modifier.padding(top = s.dp(10)).fillMaxWidth())
        }
    }
}

@Composable
private fun TopTabs(selected: AdminSection, onPick: (AdminSection) -> Unit, onBack: () -> Unit) {
    val s = LocalScale.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LauncherColors.AdminSidebar)
            .padding(horizontal = s.dp(24), vertical = s.dp(20)),
        verticalArrangement = Arrangement.spacedBy(s.dp(14)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AdminText(
                stringResource(R.string.admin_title),
                34f,
                900,
                color = LauncherColors.White,
                modifier = Modifier.weight(1f).padding(start = s.dp(16)),
            )
            BackToHerButton(onBack, Modifier.padding(start = s.dp(20)))
        }
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
        ) {
            AdminSection.entries.forEach { section ->
                SectionTab(
                    section = section,
                    selected = section == selected,
                    onClick = { onPick(section) },
                    modifier = Modifier.weight(1f),
                    fontPx = 22f,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SectionTab(
    section: AdminSection,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    fontPx: Float,
    textAlign: TextAlign,
) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(18))
    Box(
        modifier = modifier
            .height(s.dp(68))
            .clip(shape)
            .background(if (selected) LauncherColors.White else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = s.dp(if (textAlign == TextAlign.Start) 20 else 8)),
        contentAlignment = if (textAlign == TextAlign.Start) Alignment.CenterStart else Alignment.Center,
    ) {
        AdminText(
            stringResource(section.label),
            fontPx,
            800,
            color = if (selected) LauncherColors.PrimaryText else LauncherColors.White,
            maxLines = 2,
            textAlign = textAlign,
            lineHeight = 1.1f,
        )
    }
}

@Composable
private fun BackToHerButton(onBack: () -> Unit, modifier: Modifier) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(18))
    Box(
        modifier = modifier
            .height(s.dp(68))
            .clip(shape)
            .border(s.dp(2), LauncherColors.AdminSidebarBorder, shape)
            .clickable(role = Role.Button, onClick = onBack)
            .padding(horizontal = s.dp(20)),
        contentAlignment = Alignment.Center,
    ) {
        AdminText(
            stringResource(R.string.admin_back_to_her_screen),
            22f,
            800,
            color = LauncherColors.White,
            maxLines = 2,
            textAlign = TextAlign.Center,
            lineHeight = 1.1f,
        )
    }
}
