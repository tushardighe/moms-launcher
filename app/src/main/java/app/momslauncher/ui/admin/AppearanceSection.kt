package app.momslauncher.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.momslauncher.LauncherUiState
import app.momslauncher.LauncherViewModel
import app.momslauncher.R
import app.momslauncher.data.AccentColour
import app.momslauncher.data.TextSize
import app.momslauncher.ui.theme.LocalScale

/** PRD 7.5: colour, text size, flowers and the name in the greeting. */
@Composable
internal fun AppearanceSection(state: LauncherUiState, vm: LauncherViewModel) {
    val s = LocalScale.current
    val look = state.config.appearance

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
    ) {
        SectionHeader(
            title = stringResource(R.string.admin_section_appearance),
            subtitle = stringResource(R.string.admin_look_subtitle),
        )
        Column(verticalArrangement = Arrangement.spacedBy(s.dp(14))) {
            SettingCard(stringResource(R.string.admin_look_colour)) {
                listOf(
                    AccentColour.Rose to R.string.admin_look_colour_rose,
                    AccentColour.Plum to R.string.admin_look_colour_plum,
                    AccentColour.Lavender to R.string.admin_look_colour_lavender,
                ).forEach { (colour, label) ->
                    PillOption(stringResource(label), look.colour == colour, onClick = { vm.setColour(colour) })
                }
            }
            SettingCard(stringResource(R.string.admin_look_text_size)) {
                listOf(
                    TextSize.Large to R.string.admin_look_text_large,
                    TextSize.ExtraLarge to R.string.admin_look_text_extra_large,
                ).forEach { (size, label) ->
                    PillOption(stringResource(label), look.textSize == size, onClick = { vm.setTextSize(size) })
                }
            }
            SettingCard(stringResource(R.string.admin_look_flowers)) {
                PillOption(stringResource(R.string.admin_look_on), look.flowers, onClick = { vm.setFlowers(true) })
                PillOption(stringResource(R.string.admin_look_off), !look.flowers, onClick = { vm.setFlowers(false) })
            }
            GreetingNameCard(look.greetingName, onChange = vm::setGreetingName)
        }
    }
}

@Composable
private fun SettingCard(title: String, options: @Composable RowScope.() -> Unit) {
    val s = LocalScale.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = s.dp(92))
            .adminCard(s, radiusPx = 20)
            .padding(horizontal = s.dp(24), vertical = s.dp(12)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(20)),
    ) {
        AdminText(title, 24f, 900, modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(s.dp(10)),
            content = options,
        )
    }
}

@Composable
private fun GreetingNameCard(stored: String, onChange: (String) -> Unit) {
    val s = LocalScale.current
    val name = rememberTextFieldState(stored)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = s.dp(92))
            .adminCard(s, radiusPx = 20)
            .padding(horizontal = s.dp(24), vertical = s.dp(12)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.dp(20)),
    ) {
        AdminText(stringResource(R.string.admin_look_name), 24f, 900, modifier = Modifier.weight(1f))
        AdminTextField(
            state = name,
            placeholder = stringResource(R.string.admin_look_name_placeholder),
            fontPx = 21f,
            weight = 600,
            modifier = Modifier.width(s.dp(380)).height(s.dp(56)),
            paddingPx = 18,
            accessibilityLabel = stringResource(R.string.admin_look_name),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            syncValue = stored,
            onTextChange = onChange,
        )
    }
}
