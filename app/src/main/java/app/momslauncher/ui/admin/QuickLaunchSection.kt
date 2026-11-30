package app.momslauncher.ui.admin

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale

private class QuickAction(@param:StringRes val label: Int, @param:StringRes val hint: Int, val onClick: () -> Unit)

/** PRD 7.6: six large shortcuts (Files only when a file manager resolves). */
@Composable
internal fun QuickLaunchSection(state: LauncherUiState, vm: LauncherViewModel, onAllApps: () -> Unit) {
    val s = LocalScale.current
    val actions = buildList {
        add(QuickAction(R.string.admin_quick_settings, R.string.admin_quick_settings_hint, vm::openSettings))
        add(QuickAction(R.string.admin_quick_play_store, R.string.admin_quick_play_store_hint, vm::openPlayStore))
        add(QuickAction(R.string.admin_quick_all_apps, R.string.admin_quick_all_apps_hint, onAllApps))
        if (state.filesAvailable) {
            add(QuickAction(R.string.admin_quick_files, R.string.admin_quick_files_hint, vm::openFiles))
        }
        add(QuickAction(R.string.admin_quick_update, R.string.admin_quick_update_hint, vm::openSoftwareUpdate))
        add(QuickAction(R.string.admin_quick_home_app, R.string.admin_quick_home_app_hint, vm::openHomeSettings))
    }
    // 3 x 2 as in the mockup; portrait is too narrow for three, so 2 x 3 there.
    val columns = if (s.landscape) 3 else 2
    val rows = (QUICK_SLOTS + columns - 1) / columns

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(s.dp(18))) {
        SectionHeader(
            title = stringResource(R.string.admin_section_quick_launch),
            subtitle = stringResource(R.string.admin_quick_subtitle),
        )
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(s.dp(20)),
        ) {
            repeat(rows) { r ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(s.dp(20)),
                ) {
                    repeat(columns) { c ->
                        val action = actions.getOrNull(r * columns + c)
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        if (action != null) QuickButton(action, cell) else Spacer(cell)
                    }
                }
            }
        }
    }
}

private const val QUICK_SLOTS = 6

@Composable
private fun QuickButton(action: QuickAction, modifier: Modifier) {
    val s = LocalScale.current
    Column(
        modifier = modifier
            .adminCard(s, radiusPx = 26)
            .clickable(role = Role.Button, onClick = action.onClick)
            .padding(horizontal = s.dp(28), vertical = s.dp(12)),
        verticalArrangement = Arrangement.spacedBy(s.dp(8), Alignment.CenterVertically),
        horizontalAlignment = Alignment.Start,
    ) {
        AdminText(stringResource(action.label), 30f, 900, lineHeight = 1.1f, maxLines = 2)
        AdminText(
            stringResource(action.hint),
            20f,
            600,
            color = LauncherColors.SecondaryTextAdmin,
            lineHeight = 1.3f,
            maxLines = 3,
        )
    }
}

/** Quick launch, All apps: every launchable app on the tablet; a tap opens it. */
@Composable
internal fun AllAppsPage(state: LauncherUiState, vm: LauncherViewModel, onBack: () -> Unit) {
    val s = LocalScale.current
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val apps = remember(state.installedApps, query) { state.installedApps.filterByName(query) { it.label } }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(s.dp(18))) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.dp(20)),
        ) {
            AdminButton(
                onClick = onBack,
                modifier = Modifier.height(s.dp(60)),
                shape = RoundedCornerShape(s.dp(30)),
                borderColor = AdminAccent,
            ) {
                Box(Modifier.padding(start = s.dp(16), end = s.dp(24))) {
                    IconLabel(
                        AdminIcons.ChevronLeft,
                        stringResource(R.string.admin_section_quick_launch),
                        AdminAccent,
                        fontPx = 22f,
                        iconPx = 26,
                    )
                }
            }
            AdminText(stringResource(R.string.admin_quick_all_apps), 38f, 900, maxLines = 1)
        }
        AdminText(
            stringResource(R.string.admin_all_apps_subtitle),
            21f,
            600,
            color = LauncherColors.SecondaryTextAdmin,
        )
        AppSearchField(search, Modifier.fillMaxWidth())
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(s.dp(8)),
            contentPadding = PaddingValues(end = s.dp(6)),
        ) {
            items(apps, key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = s.dp(64))
                        .adminCard(s, radiusPx = 16)
                        .clickable(role = Role.Button) { vm.launchFromAdmin(app.packageName) }
                        .padding(horizontal = s.dp(16), vertical = s.dp(6)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
                ) {
                    AppIcon(app.icon, app.label, 40, LauncherColors.badgeTint(2))
                    AdminText(app.label, 22f, 800, maxLines = 2, modifier = Modifier.weight(1f))
                }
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
