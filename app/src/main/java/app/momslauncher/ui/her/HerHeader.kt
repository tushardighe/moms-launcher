package app.momslauncher.ui.her

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import app.momslauncher.LauncherUiState
import app.momslauncher.R
import app.momslauncher.domain.GreetingPeriod
import app.momslauncher.domain.greetingPeriod
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.LocalAccent
import app.momslauncher.ui.theme.rememberScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val HOLD_MILLIS = 2_000L
private const val RING_START_MILLIS = 500L
private const val RING_STROKE = 6

private const val MINUTE_MILLIS = 60_000L

/**
 * The frame shared by her two screens: padding of 44 top and 48 elsewhere, the header, a 30 px gap,
 * then [content]. The pink ground and the background flowers are drawn by the host behind the
 * system bars, so the flowers run off the physical screen edges.
 */
@Composable
internal fun HerScreenFrame(
    state: LauncherUiState,
    onAdminHeld: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = rememberScale()
    Column(
        Modifier
            .fillMaxSize()
            .padding(
                start = scale.dp(48),
                top = scale.dp(44),
                end = scale.dp(48),
                bottom = scale.dp(48),
            ),
    ) {
        HerHeader(state, onAdminHeld)
        Spacer(Modifier.height(scale.dp(30)))
        content()
    }
}

/** Greeting and date on the left; clock and the admin flower on the right (PRD 6.1). */
@Composable
private fun HerHeader(state: LauncherUiState, onAdminHeld: () -> Unit) {
    val scale = rememberScale()
    val accent = LocalAccent.current
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val now = rememberMinuteClock()

    val is24Hour = DateFormat.is24HourFormat(context)
    val timeZoneId = TimeZone.getDefault().id
    val formats = remember(locale, is24Hour, timeZoneId) { HeaderFormats(locale, is24Hour) }
    val date = Date(now)

    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    val greetingWord = stringResource(
        when (greetingPeriod(hour)) {
            GreetingPeriod.Morning -> R.string.greeting_morning
            GreetingPeriod.Afternoon -> R.string.greeting_afternoon
            GreetingPeriod.Evening -> R.string.greeting_evening
        },
    )
    val name = state.config.appearance.greetingName.trim()
    val greeting = if (name.isEmpty()) greetingWord else stringResource(R.string.greeting_with_name, greetingWord, name)

    val greetingPx = if (scale.landscape) 52f else 46f
    val clockPx = if (scale.landscape) 84f else 68f

    Row(
        Modifier.fillMaxWidth().heightIn(min = scale.dp(124)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(scale.dp(24)),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(scale.dp(2))) {
            ShrinkToFitText(
                text = greeting,
                style = scale.herText(greetingPx, 900, accent),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start,
                contentAlignment = Alignment.CenterStart,
            )
            ShrinkToFitText(
                text = formats.date.format(date),
                style = scale.herText(30f, 600, LauncherColors.SecondaryTextHer),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start,
                contentAlignment = Alignment.CenterStart,
            )
            BatteryLine(Modifier.padding(top = scale.dp(6)))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(scale.dp(28)),
        ) {
            BasicText(
                text = formats.time.format(date),
                style = scale.herText(clockPx, 900, accent),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
            AdminFlower(onHeld = onAdminHeld)
        }
    }
}

/** Date like "Monday 30 November" and time per the system 12/24-hour setting, both localized. */
private class HeaderFormats(locale: Locale, is24Hour: Boolean) {
    val date = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)

    // In 12-hour mode the AM/PM marker is dropped: it would crowd the 84 px clock in portrait, and
    // the greeting already says morning, afternoon or evening.
    val time = SimpleDateFormat(
        if (is24Hour) {
            DateFormat.getBestDateTimePattern(locale, "Hm")
        } else {
            DateFormat.getBestDateTimePattern(locale, "hm").replace(AM_PM, "").trim()
        },
        locale,
    )

    private companion object {
        // 'a' with any surrounding plain, no-break or narrow no-break spaces.
        val AM_PM = Regex("[\\s\\u00A0\\u202F]*a+[\\s\\u00A0\\u202F]*")
    }
}

/**
 * The current time in millis, updated just after each minute boundary, when the clock or time zone
 * is changed (this also fires when the 12/24-hour setting changes), and when the app comes back.
 */
@Composable
private fun rememberMinuteClock(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            delay(MINUTE_MILLIS - current % MINUTE_MILLIS + 20)
            now = System.currentTimeMillis()
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LifecycleStartEffect(Unit) {
        now = System.currentTimeMillis()
        onStopOrDispose { }
    }

    return now
}

/**
 * The admin entry (PRD 7.1): press and hold for 2 seconds. A ring fills around the flower from the
 * 0.5 s mark; releasing (or sliding off) early cancels. A short tap does nothing, silently.
 */
@Composable
private fun AdminFlower(onHeld: () -> Unit) {
    val scale = rememberScale()
    val accent = LocalAccent.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnHeld by rememberUpdatedState(onHeld)
    val description = stringResource(R.string.her_admin_flower_description)

    Canvas(
        Modifier
            .size(scale.dp(112))
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val ring = scope.launch {
                        delay(RING_START_MILLIS)
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween((HOLD_MILLIS - RING_START_MILLIS).toInt(), easing = LinearEasing),
                        )
                    }
                    // Non-null means the finger lifted or slid off before the 2 seconds were up.
                    val endedEarly = withTimeoutOrNull(HOLD_MILLIS) {
                        waitForUpOrCancellation()
                        true
                    }
                    ring.cancel()
                    scope.launch { progress.snapTo(0f) }
                    if (endedEarly == null) currentOnHeld()
                }
            },
    ) {
        drawFlower(Offset.Zero, size.minDimension, LauncherColors.FlowerPetalAdmin, LauncherColors.FlowerCentreAdmin)
        val fraction = progress.value
        if (fraction > 0f) {
            val stroke = scale.dp(RING_STROKE).toPx()
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
