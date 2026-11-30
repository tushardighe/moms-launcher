package app.momslauncher.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.momslauncher.ConfiguredApp
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.data.LauncherConfig
import app.momslauncher.platform.AppInfo
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale

/** PRD 7.3: what is on her screen (left) and every app on the tablet (right). */
@Composable
internal fun HomeTilesSection(state: LauncherUiState, vm: LauncherViewModel) {
    val s = LocalScale.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(s.dp(18))) {
        SectionHeader(
            title = stringResource(R.string.admin_section_home_tiles),
            subtitle = stringResource(R.string.admin_tiles_subtitle),
        )
        if (state.remoteManaged) {
            ManagedBanner()
            ManagedAppsColumn(state, Modifier.fillMaxWidth().weight(1f))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(s.dp(24)),
            ) {
                ChosenAppsColumn(state, vm, Modifier.weight(1f).fillMaxHeight())
                PickableAppsColumn(state, vm, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** Her home tiles while they follow the remote sheet: shown, not editable. */
@Composable
private fun ManagedAppsColumn(state: LauncherUiState, modifier: Modifier) {
    val s = LocalScale.current
    val apps = state.adminApps
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(10)),
    ) {
        AdminText(
            stringResource(R.string.admin_tiles_on_her_screen, apps.size + 1, LauncherConfig.MAX_APPS + 1),
            22f,
            900,
        )
        LockedYouTubeRow()
        apps.forEachIndexed { index, app ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(s.dp(72))
                    .adminCard(s, radiusPx = 18)
                    .padding(horizontal = s.dp(16)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
            ) {
                AppIcon(app.icon, app.label, 44, LauncherColors.badgeTint(index + 1))
                AdminText(app.label, 24f, 900, maxLines = 1, modifier = Modifier.weight(1f))
                if (!app.installed) NotInstalledTag()
            }
        }
    }
}

@Composable
private fun ChosenAppsColumn(state: LauncherUiState, vm: LauncherViewModel, modifier: Modifier) {
    val s = LocalScale.current
    var renaming by remember { mutableStateOf<String?>(null) }
    val apps = state.adminApps

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(10)),
    ) {
        AdminText(
            stringResource(R.string.admin_tiles_on_her_screen, apps.size + 1, LauncherConfig.MAX_APPS + 1),
            22f,
            900,
        )
        LockedYouTubeRow()
        apps.forEachIndexed { index, app ->
            key(app.packageName) {
                ChosenAppRow(
                    app = app,
                    index = index,
                    count = apps.size,
                    ownName = state.installedApps.firstOrNull { it.packageName == app.packageName }?.label
                        ?: app.packageName,
                    renaming = renaming == app.packageName,
                    onRenameStart = { renaming = app.packageName },
                    onRenameEnd = { if (renaming == app.packageName) renaming = null },
                    vm = vm,
                )
            }
        }
        if (apps.isEmpty()) {
            AdminText(
                stringResource(R.string.admin_tiles_none_chosen),
                19f,
                600,
                color = LauncherColors.SecondaryTextAdmin,
                lineHeight = 1.3f,
                modifier = Modifier.padding(horizontal = s.dp(4), vertical = s.dp(6)),
            )
        }
    }
}

@Composable
private fun LockedYouTubeRow() {
    val s = LocalScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(s.dp(72))
            .adminCard(s, radiusPx = 18, borderColor = LauncherColors.TileBorder, fill = LauncherColors.AdminSoftPink)
            .padding(horizontal = s.dp(16)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
    ) {
        AdminIcon(AdminIcons.Lock, LauncherColors.PrimaryText, 30)
        AdminText(
            stringResource(R.string.admin_youtube),
            24f,
            900,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        AdminText(
            stringResource(R.string.admin_tiles_always_first),
            18f,
            800,
            color = LauncherColors.SecondaryTextAdmin,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChosenAppRow(
    app: ConfiguredApp,
    index: Int,
    count: Int,
    ownName: String,
    renaming: Boolean,
    onRenameStart: () -> Unit,
    onRenameEnd: () -> Unit,
    vm: LauncherViewModel,
) {
    val s = LocalScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(s.dp(72))
            .adminCard(s, radiusPx = 18)
            .padding(start = s.dp(16), end = s.dp(12)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
    ) {
        // Badge tint follows her tile position: YouTube is tile 0, so this app is tile index + 1.
        AppIcon(app.icon, app.label, 44, LauncherColors.badgeTint(index + 1))
        if (renaming) {
            RenameField(
                app = app,
                ownName = ownName,
                onDone = onRenameEnd,
                onRename = { vm.renameApp(app.packageName, it) },
                modifier = Modifier.weight(1f).height(s.dp(52)),
            )
        } else {
            val renameLabel = stringResource(R.string.admin_tiles_rename, app.label)
            // The Not installed tag sits under the name so the name keeps the row's spare width.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClickLabel = renameLabel, role = Role.Button, onClick = onRenameStart),
                verticalArrangement = Arrangement.spacedBy(s.dp(2), Alignment.CenterVertically),
            ) {
                AdminText(app.label, if (app.installed) 24f else 21f, 900, maxLines = 1)
                if (!app.installed) NotInstalledTag()
            }
        }
        ReorderButtons(index, count) { vm.moveApp(app.packageName, it) }
        SquareIconButton(
            icon = AdminIcons.Close,
            tint = AdminAccent,
            accessibilityLabel = stringResource(R.string.admin_tiles_remove_from_screen),
            onClick = { vm.removeApp(app.packageName) },
            iconPx = 24,
        )
    }
}

/**
 * Inline rename. Saves on every keystroke; an empty field, or the app's own name, stores no
 * custom label so her tile goes back to the app's own (localized) name.
 */
@Composable
private fun RenameField(
    app: ConfiguredApp,
    ownName: String,
    onDone: () -> Unit,
    onRename: (String?) -> Unit,
    modifier: Modifier,
) {
    val initial = app.customLabel ?: app.label
    val field: TextFieldState = rememberTextFieldState(initial, TextRange(0, initial.length))
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AdminTextField(
        state = field,
        placeholder = ownName,
        fontPx = 22f,
        weight = 900,
        modifier = modifier,
        paddingPx = 12,
        accessibilityLabel = stringResource(R.string.admin_tiles_rename, ownName),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        focusRequester = focusRequester,
        onFocusChange = { focused -> if (!focused) onDone() },
        onTextChange = { text -> onRename(text.trim().takeUnless { it.isEmpty() || it == ownName }) },
    )
}

@Composable
private fun NotInstalledTag() {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(12))
    Box(
        modifier = Modifier
            .clip(shape)
            .background(LauncherColors.AdminSoftPink, shape)
            .border(s.dp(2), LauncherColors.TileBorder, shape)
            .padding(horizontal = s.dp(8), vertical = s.dp(1)),
    ) {
        AdminText(
            stringResource(R.string.admin_tiles_not_installed),
            14f,
            800,
            color = AdminAccent,
            maxLines = 1,
            lineHeight = 1.1f,
        )
    }
}

@Composable
private fun PickableAppsColumn(state: LauncherUiState, vm: LauncherViewModel, modifier: Modifier) {
    val s = LocalScale.current
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val apps = remember(state.pickableApps, query) { state.pickableApps.filterByName(query) { it.label } }
    val chosen = remember(state.config.apps) { state.config.apps.mapTo(HashSet()) { it.packageName } }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(s.dp(10))) {
        AdminText(stringResource(R.string.admin_tiles_all_apps), 22f, 900, maxLines = 1)
        AppSearchField(search, Modifier.fillMaxWidth())
        if (!state.canAddApp) {
            AdminText(
                stringResource(R.string.admin_tiles_full),
                18f,
                600,
                color = LauncherColors.SecondaryTextAdmin,
                lineHeight = 1.3f,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(s.dp(8)),
            contentPadding = PaddingValues(end = s.dp(6)),
        ) {
            items(apps, key = { it.packageName }) { app ->
                val isChosen = app.packageName in chosen
                PickableAppRow(
                    app = app,
                    chosen = isChosen,
                    canAdd = state.canAddApp,
                    onToggle = { if (isChosen) vm.removeApp(app.packageName) else vm.addApp(app.packageName) },
                )
            }
            if (apps.isEmpty()) {
                item {
                    AdminText(
                        stringResource(if (query.isBlank()) R.string.admin_no_apps else R.string.admin_no_apps_match),
                        19f,
                        600,
                        color = LauncherColors.SecondaryTextAdmin,
                        modifier = Modifier.padding(s.dp(6)),
                    )
                }
            }
        }
    }
}

@Composable
private fun PickableAppRow(app: AppInfo, chosen: Boolean, canAdd: Boolean, onToggle: () -> Unit) {
    val s = LocalScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = s.dp(64))
            .adminCard(s, radiusPx = 16)
            .padding(start = s.dp(16), end = s.dp(12), top = s.dp(6), bottom = s.dp(6)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
    ) {
        AppIcon(app.icon, app.label, 40, LauncherColors.badgeTint(2))
        AdminText(app.label, 22f, 800, maxLines = 2, modifier = Modifier.weight(1f))
        AdminButton(
            onClick = onToggle,
            modifier = Modifier.size(s.dp(124), s.dp(46)),
            shape = RoundedCornerShape(s.dp(23)),
            fill = if (chosen) LauncherColors.White else AdminAccent,
            borderColor = AdminAccent,
            enabled = chosen || canAdd,
        ) {
            AdminText(
                stringResource(if (chosen) R.string.admin_remove else R.string.admin_add),
                19f,
                900,
                color = if (chosen) AdminAccent else LauncherColors.White,
                maxLines = 1,
            )
        }
    }
}
