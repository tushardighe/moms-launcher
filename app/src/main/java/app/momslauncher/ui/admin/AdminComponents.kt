package app.momslauncher.ui.admin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.momslauncher.R
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalScale
import app.momslauncher.ui.theme.Scale
import app.momslauncher.ui.theme.textStyle
import kotlinx.coroutines.flow.drop

/** Admin keeps the mockup's rose for its own controls; the Appearance colour only changes her screens. */
internal val AdminAccent = LauncherColors.AccentRose

private const val DISABLED_ALPHA = 0.4f

@Composable
internal fun AdminText(
    text: String,
    fontPx: Float,
    weight: Int,
    modifier: Modifier = Modifier,
    color: Color = LauncherColors.PrimaryText,
    lineHeight: Float = 1.15f,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start,
) {
    val s = LocalScale.current
    BasicText(
        text = text,
        modifier = modifier,
        style = s.textStyle(fontPx, weight, color, lineHeight).copy(textAlign = textAlign),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Section title (38 px) and its one-line explanation (21 px), as at the top of every admin section. */
@Composable
internal fun SectionHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(s.dp(18))) {
        AdminText(title, 38f, 900)
        AdminText(subtitle, 21f, 600, color = LauncherColors.SecondaryTextAdmin, lineHeight = 1.3f)
    }
}

/** White card with a 2 px border, clipped so ripples stay inside the corners. */
internal fun Modifier.adminCard(
    s: Scale,
    radiusPx: Int,
    borderColor: Color = LauncherColors.AdminCardBorder,
    fill: Color = LauncherColors.White,
): Modifier {
    val shape = RoundedCornerShape(s.dp(radiusPx))
    return clip(shape).background(fill, shape).border(s.dp(2), borderColor, shape)
}

/** A clickable surface: dims and ignores taps when disabled. */
@Composable
internal fun AdminButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape,
    fill: Color = LauncherColors.White,
    borderColor: Color? = null,
    enabled: Boolean = true,
    accessibilityLabel: String? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val s = LocalScale.current
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(shape)
            .background(fill, shape)
            .then(if (borderColor != null) Modifier.border(s.dp(2), borderColor, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(
                if (accessibilityLabel != null) {
                    Modifier.semantics { contentDescription = accessibilityLabel }
                } else {
                    Modifier
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/** The 50 x 50 bordered square used for Move up, Move down and Remove. */
@Composable
internal fun SquareIconButton(
    icon: ImageVector,
    tint: Color,
    accessibilityLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    widthPx: Int = 50,
    heightPx: Int = 50,
    iconPx: Int = 26,
) {
    val s = LocalScale.current
    AdminButton(
        onClick = onClick,
        modifier = modifier.size(s.dp(widthPx), s.dp(heightPx)),
        shape = RoundedCornerShape(s.dp(14)),
        borderColor = LauncherColors.AdminCardBorder,
        enabled = enabled,
        accessibilityLabel = accessibilityLabel,
    ) {
        AdminIcon(icon, tint, iconPx)
    }
}

@Composable
internal fun AdminIcon(icon: ImageVector, tint: Color, sizePx: Int, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    Image(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier.size(s.dp(sizePx)),
        colorFilter = ColorFilter.tint(tint),
    )
}

/** Move up / Move down / Remove for a row at [index] of [count]. */
@Composable
internal fun ReorderButtons(
    index: Int,
    count: Int,
    onMove: (Int) -> Unit,
) {
    SquareIconButton(
        icon = AdminIcons.ChevronUp,
        tint = LauncherColors.PrimaryText,
        accessibilityLabel = stringResource(R.string.admin_move_up),
        onClick = { onMove(-1) },
        enabled = index > 0,
    )
    SquareIconButton(
        icon = AdminIcons.ChevronDown,
        tint = LauncherColors.PrimaryText,
        accessibilityLabel = stringResource(R.string.admin_move_down),
        onClick = { onMove(1) },
        enabled = index < count - 1,
    )
}

/** A rounded pill option (Appearance); filled when selected, as in the mockup. */
@Composable
internal fun PillOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(28))
    Box(
        modifier = modifier
            .height(s.dp(56))
            .clip(shape)
            .background(if (selected) AdminAccent else LauncherColors.White, shape)
            .border(s.dp(2), AdminAccent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = s.dp(24)),
        contentAlignment = Alignment.Center,
    ) {
        AdminText(
            label,
            20f,
            900,
            color = if (selected) LauncherColors.White else AdminAccent,
            maxLines = 1,
        )
    }
}

/** An app's real icon, or (when it is not installed) a tinted circle with its initial. */
@Composable
internal fun AppIcon(icon: ImageBitmap?, label: String, sizePx: Int, tint: Color, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = modifier.size(s.dp(sizePx)))
    } else {
        Box(
            modifier = modifier.size(s.dp(sizePx)).clip(CircleShape).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            AdminText(label.take(1).uppercase(), sizePx / 2f, 900, maxLines = 1)
        }
    }
}

/**
 * Single-line admin text field. The text lives in [state], so typing stays responsive; every change
 * the admin makes is reported through [onTextChange] (which saves it). [syncValue], when given, is
 * the stored value: an external change to it (such as link normalization) replaces the text while
 * the field is not being edited. Values that are just this field's own saves arriving back, possibly
 * late and out of date, are ignored, and text set by a sync is not reported again.
 */
@Composable
internal fun AdminTextField(
    state: TextFieldState,
    placeholder: String,
    fontPx: Float,
    weight: Int,
    modifier: Modifier = Modifier,
    paddingPx: Int = 14,
    radiusPx: Int = 14,
    accessibilityLabel: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    syncValue: String? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
    onTextChange: ((String) -> Unit)? = null,
) {
    val s = LocalScale.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    val latestOnFocusChange by rememberUpdatedState(onFocusChange)

    // Values reported since the stored value last caught up with the field; plain holders, as they
    // never drive drawing.
    val reported = remember(state) { ArrayList<String>() }
    val syncedText = remember(state) { arrayOfNulls<String>(1) }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { text ->
            val fromSync = text == syncedText[0]
            syncedText[0] = null
            if (!fromSync) {
                reported += text
                latestOnTextChange?.invoke(text)
            }
        }
    }
    LaunchedEffect(syncValue) {
        if (syncValue == null) return@LaunchedEffect
        val echoed = reported.indexOf(syncValue)
        if (echoed >= 0) {
            // One of our own saves arriving back (saves land in order): forget it and older ones.
            reported.subList(0, echoed + 1).clear()
            return@LaunchedEffect
        }
        if (!focused && state.text.toString() != syncValue) {
            reported.clear()
            syncedText[0] = syncValue
            state.setTextAndPlaceCursorAtEnd(syncValue)
        }
    }

    val shape = RoundedCornerShape(s.dp(radiusPx))
    val borderColor = if (focused) AdminAccent else LauncherColors.TileBorder
    BasicTextField(
        state = state,
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                if (it.isFocused != focused) {
                    focused = it.isFocused
                    latestOnFocusChange(it.isFocused)
                }
            }
            .then(
                if (accessibilityLabel != null) {
                    Modifier.semantics { contentDescription = accessibilityLabel }
                } else {
                    Modifier
                },
            ),
        textStyle = s.textStyle(fontPx, weight),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = { performDefaultAction ->
            if (keyboardOptions.imeAction == ImeAction.Next) performDefaultAction() else focusManager.clearFocus()
        },
        cursorBrush = SolidColor(AdminAccent),
        decorator = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LauncherColors.White, shape)
                    .border(s.dp(2), borderColor, shape)
                    .padding(horizontal = s.dp(paddingPx)),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (state.text.isEmpty()) {
                    AdminText(placeholder, fontPx, weight, color = LauncherColors.SecondaryTextAdmin, maxLines = 1)
                }
                innerTextField()
            }
        },
    )
}

/** The search box above the app lists (60 px high, radius 18). */
@Composable
internal fun AppSearchField(state: TextFieldState, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    AdminTextField(
        state = state,
        placeholder = stringResource(R.string.admin_search_apps),
        fontPx = 22f,
        weight = 600,
        modifier = modifier.height(s.dp(60)),
        paddingPx = 20,
        radiusPx = 18,
        accessibilityLabel = stringResource(R.string.admin_search_apps),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
    )
}

/** Case-insensitive name filter for the app lists. */
internal fun <T> List<T>.filterByName(query: String, name: (T) -> String): List<T> {
    val q = query.trim()
    return if (q.isEmpty()) this else filter { name(it).contains(q, ignoreCase = true) }
}

/** Row of icon + text used inside bordered buttons. */
@Composable
internal fun IconLabel(icon: ImageVector, label: String, color: Color, fontPx: Float, iconPx: Int) {
    val s = LocalScale.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.dp(8))) {
        AdminIcon(icon, color, iconPx)
        AdminText(label, fontPx, 900, color = color, maxLines = 1)
    }
}

/** Stroke icons from the mockup's inline SVGs (24 x 24 view box), tinted where drawn. */
internal object AdminIcons {
    val Lock: ImageVector = strokeIcon(
        name = "lock",
        width = 2f,
        cap = StrokeCap.Butt,
        join = StrokeJoin.Miter,
        path = "M7 11h10a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-10a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2z" +
            "M8 11V8a4 4 0 0 1 8 0v3",
    )
    val ChevronUp: ImageVector = strokeIcon("up", 2.6f, "M6 15l6-6 6 6")
    val ChevronDown: ImageVector = strokeIcon("down", 2.6f, "M6 9l6 6 6-6")
    val ChevronLeft: ImageVector = strokeIcon("left", 2.6f, "M15 6l-6 6 6 6")
    val Close: ImageVector = strokeIcon("close", 2.6f, "M6 6l12 12M18 6L6 18")

    private fun strokeIcon(
        name: String,
        width: Float,
        path: String,
        cap: StrokeCap = StrokeCap.Round,
        join: StrokeJoin = StrokeJoin.Round,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = cap,
        strokeLineJoin = join,
    ).build()
}
