package app.momslauncher.ui.admin

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.RemoteError
import app.momslauncher.domain.SheetProblem
import app.momslauncher.domain.SheetProblemKind
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale

/**
 * Remote setup: the link to a published sheet that lists her tiles. While a link is set, Home tiles
 * and YouTube tiles follow the sheet and are read-only on the tablet.
 */
@Composable
internal fun RemoteSection(state: LauncherUiState, vm: LauncherViewModel) {
    val s = LocalScale.current
    val stored = state.config.remote.url
    val link = rememberTextFieldState(stored)
    val on = stored.isNotBlank()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
    ) {
        SectionHeader(
            title = stringResource(R.string.admin_section_remote),
            subtitle = stringResource(R.string.admin_remote_subtitle),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .adminCard(s, radiusPx = 20)
                .padding(horizontal = s.dp(20), vertical = s.dp(18)),
            verticalArrangement = Arrangement.spacedBy(s.dp(14)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(s.dp(56)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
            ) {
                AdminTextField(
                    state = link,
                    placeholder = stringResource(R.string.admin_remote_link_placeholder),
                    fontPx = 19f,
                    weight = 600,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    accessibilityLabel = stringResource(R.string.admin_remote_link_cd),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    syncValue = stored,
                    onFocusChange = { focused -> if (!focused) vm.syncRemoteNow() },
                    onTextChange = vm::setRemoteUrl,
                )
                AdminButton(
                    onClick = vm::syncRemoteNow,
                    modifier = Modifier.fillMaxHeight(),
                    shape = RoundedCornerShape(s.dp(14)),
                    fill = AdminAccent,
                    enabled = on && !state.remote.syncing,
                ) {
                    AdminText(
                        stringResource(R.string.admin_remote_sync_now),
                        19f,
                        900,
                        color = LauncherColors.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = s.dp(20)),
                    )
                }
                AdminButton(
                    onClick = vm::turnOffRemote,
                    modifier = Modifier.fillMaxHeight(),
                    shape = RoundedCornerShape(s.dp(14)),
                    borderColor = AdminAccent,
                    enabled = on,
                ) {
                    AdminText(
                        stringResource(R.string.admin_remote_turn_off),
                        19f,
                        900,
                        color = AdminAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = s.dp(20)),
                    )
                }
            }
            RemoteStatusLines(state, on)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .adminCard(s, radiusPx = 20)
                .padding(horizontal = s.dp(24), vertical = s.dp(18)),
            verticalArrangement = Arrangement.spacedBy(s.dp(10)),
        ) {
            AdminText(stringResource(R.string.admin_remote_how_title), 24f, 900)
            listOf(
                R.string.admin_remote_how_1,
                R.string.admin_remote_how_2,
                R.string.admin_remote_how_3,
                R.string.admin_remote_how_4,
                R.string.admin_remote_how_5,
            ).forEach { step ->
                AdminText(
                    stringResource(step),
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
private fun RemoteStatusLines(state: LauncherUiState, on: Boolean) {
    val s = LocalScale.current
    val context = LocalContext.current
    val remote = state.remote
    val lastSynced = state.config.remote.lastSynced
    val error = remote.error

    val text = when {
        !on -> stringResource(R.string.admin_remote_status_off)
        remote.syncing -> stringResource(R.string.admin_remote_status_syncing)
        error != null -> stringResource(
            when (error) {
                RemoteError.BadLink -> R.string.admin_remote_error_bad_link
                RemoteError.Unreachable -> R.string.admin_remote_error_unreachable
                RemoteError.NotASheet -> R.string.admin_remote_error_not_a_sheet
                RemoteError.Empty -> R.string.admin_remote_error_empty
                RemoteError.RowErrors -> R.string.admin_remote_error_rows
            },
        )
        lastSynced > 0 -> stringResource(
            R.string.admin_remote_status_ok,
            DateUtils.formatDateTime(
                context,
                lastSynced,
                DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL,
            ),
        )
        else -> stringResource(R.string.admin_remote_status_never)
    }
    val isError = on && !remote.syncing && error != null
    AdminText(
        text,
        19f,
        if (isError) 800 else 600,
        color = if (isError) AdminAccent else LauncherColors.SecondaryTextAdmin,
        lineHeight = 1.3f,
    )

    if (!on || remote.syncing || remote.problems.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(s.dp(4))) {
        if (error == null) {
            AdminText(
                stringResource(R.string.admin_remote_skipped),
                19f,
                800,
                color = LauncherColors.SecondaryTextAdmin,
                lineHeight = 1.3f,
            )
        }
        remote.problems.take(MAX_PROBLEMS_SHOWN).forEach { problem ->
            AdminText(problemText(problem), 19f, 600, lineHeight = 1.3f)
        }
    }
}

@Composable
private fun problemText(problem: SheetProblem): String = stringResource(
    when (problem.kind) {
        SheetProblemKind.UnknownType -> R.string.admin_remote_row_unknown_type
        SheetProblemKind.BadLink -> R.string.admin_remote_row_bad_link
        SheetProblemKind.MissingApp -> R.string.admin_remote_row_missing_app
        SheetProblemKind.AppNotFound -> R.string.admin_remote_row_app_not_found
        SheetProblemKind.TooManyApps -> R.string.admin_remote_row_too_many_apps
        SheetProblemKind.TooManyYouTube -> R.string.admin_remote_row_too_many_youtube
        SheetProblemKind.BadPicture -> R.string.admin_remote_row_bad_picture
    },
    problem.row,
)

/** Shown at the top of Home tiles and YouTube tiles while they follow the sheet. */
@Composable
internal fun ManagedBanner(modifier: Modifier = Modifier) {
    val s = LocalScale.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .adminCard(s, radiusPx = 18, borderColor = LauncherColors.TileBorder, fill = LauncherColors.AdminSoftPink)
            .padding(horizontal = s.dp(18), vertical = s.dp(14)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(14)),
    ) {
        AdminIcon(AdminIcons.Lock, LauncherColors.PrimaryText, 30)
        AdminText(
            stringResource(R.string.admin_remote_managed),
            19f,
            700,
            lineHeight = 1.3f,
            modifier = Modifier.weight(1f),
        )
    }
}

private const val MAX_PROBLEMS_SHOWN = 12
