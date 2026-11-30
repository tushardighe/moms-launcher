package app.momslauncher.ui.her

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import app.momslauncher.R
import app.momslauncher.domain.BatteryAdvice
import app.momslauncher.domain.BatteryStatus
import app.momslauncher.ui.theme.LauncherColors
import app.momslauncher.ui.theme.rememberScale

private val LowGround = Color(0xFFFFE08A)
private val VeryLowGround = Color(0xFFC62828)
private val ChargingFill = Color(0xFF2E7D32)

/**
 * The battery line under the date: a small battery picture, the percentage, and a reminder to charge
 * when it runs low or to unplug when it is full. The reminders sit on a coloured ground so she
 * notices them. Draws nothing until the system has reported the battery.
 */
@Composable
internal fun BatteryLine(modifier: Modifier = Modifier) {
    val battery = rememberBatteryStatus() ?: return
    val scale = rememberScale()
    val advice = battery.advice

    val text = when (advice) {
        BatteryAdvice.Normal -> stringResource(R.string.her_battery_normal, battery.percent)
        BatteryAdvice.Charging -> stringResource(R.string.her_battery_charging, battery.percent)
        BatteryAdvice.Full -> stringResource(R.string.her_battery_full)
        BatteryAdvice.Low -> stringResource(R.string.her_battery_low, battery.percent)
        BatteryAdvice.VeryLow -> stringResource(R.string.her_battery_very_low, battery.percent)
    }
    val ground = when (advice) {
        BatteryAdvice.Low -> LowGround
        BatteryAdvice.VeryLow -> VeryLowGround
        else -> null
    }
    val ink = when (advice) {
        BatteryAdvice.VeryLow -> LauncherColors.White
        BatteryAdvice.Low -> LauncherColors.PrimaryText
        else -> LauncherColors.SecondaryTextHer
    }
    val fill = when (advice) {
        BatteryAdvice.Charging, BatteryAdvice.Full -> ChargingFill
        else -> ink
    }

    Row(
        modifier = modifier
            .then(
                if (ground != null) {
                    Modifier
                        .background(ground, RoundedCornerShape(scale.dp(16)))
                        .padding(horizontal = scale.dp(14), vertical = scale.dp(6))
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(scale.dp(12)),
    ) {
        BatteryPicture(battery.percent, outline = ink, fill = fill, modifier = Modifier.size(scale.dp(46), scale.dp(24)))
        ShrinkToFitText(
            text = text,
            style = scale.herText(if (ground != null) 30f else 28f, if (ground != null) 800 else 600, ink),
            modifier = Modifier.weight(1f, fill = false),
            textAlign = TextAlign.Start,
            contentAlignment = Alignment.CenterStart,
            minScale = 0.7f,
        )
    }
}

/** A battery outline with a tip on the right, filled from the left in proportion to [percent]. */
@Composable
private fun BatteryPicture(percent: Int, outline: Color, fill: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = size.height * 0.11f
        val tipWidth = size.width * 0.07f
        val bodyWidth = size.width - tipWidth - stroke
        val corner = CornerRadius(size.height * 0.2f)
        drawRoundRect(
            color = outline,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(bodyWidth, size.height - stroke),
            cornerRadius = corner,
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(bodyWidth + stroke, size.height * 0.3f),
            size = Size(tipWidth, size.height * 0.4f),
            cornerRadius = CornerRadius(tipWidth / 2),
        )
        val inset = stroke * 2
        val room = bodyWidth - stroke - inset
        // Even a nearly empty battery shows a sliver, so the picture never looks broken.
        val filled = (room * percent / 100f).coerceAtLeast(room * 0.06f)
        drawRoundRect(
            color = fill,
            topLeft = Offset(stroke / 2 + inset * 0.75f, inset),
            size = Size(filled, size.height - inset * 2),
            cornerRadius = CornerRadius(size.height * 0.08f),
        )
    }
}

/** The battery as the system last reported it, kept up to date; null before the first report. */
@Composable
private fun rememberBatteryStatus(): BatteryStatus? {
    val context = LocalContext.current
    var status by remember { mutableStateOf<BatteryStatus?>(null) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                status = intent.toBatteryStatus() ?: status
            }
        }
        // The battery broadcast is sticky: registering returns the latest one straight away.
        val latest = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        latest?.toBatteryStatus()?.let { status = it }
        onDispose { context.unregisterReceiver(receiver) }
    }
    return status
}

private fun Intent.toBatteryStatus(): BatteryStatus? = BatteryStatus.of(
    level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
    scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1),
    plugged = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
    full = getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL,
)
