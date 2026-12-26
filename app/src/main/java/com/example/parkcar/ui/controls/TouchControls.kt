package com.example.parkcar.ui.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parkcar.model.Gear
import com.example.ui.theme.AmberReverse
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateGlass
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Multi-turn rotary steering wheel supporting ±486° (2.7 full turns lock-to-lock).
 * Shows an optional Coach Target angle tick on the outer ring!
 */
@Composable
fun SteeringWheelControl(
    wheelAngleDeg: Float,
    maxAngleDeg: Float,
    targetAngleDeg: Float?,
    sensitivity: Float,
    wheelSize: Dp,
    opacity: Float,
    onWheelDeltaDeg: (Float) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastTouchAngle by remember { mutableFloatStateOf(0f) }

    val targetError = targetAngleDeg?.let { abs(it - wheelAngleDeg) }
    val ringColor by animateColorAsState(
        targetValue = when {
            targetError == null -> CyanPrimary.copy(alpha = 0.5f)
            targetError < 35f -> EmeraldSafe
            targetError < 110f -> AmberReverse
            else -> CoralDanger
        },
        label = "wheel_ring"
    )

    Box(
        modifier = modifier
            .size(wheelSize)
            .alpha(opacity)
            .testTag("steering_wheel_control")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sensitivity) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val c = Offset(size.width * 0.5f, size.height * 0.5f)
                            lastTouchAngle = atan2(pos.y - c.y, pos.x - c.x)
                            onDragActiveChange(true)
                        },
                        onDragEnd = { onDragActiveChange(false) },
                        onDragCancel = { onDragActiveChange(false) },
                        onDrag = { change, _ ->
                            change.consume()
                            val c = Offset(size.width * 0.5f, size.height * 0.5f)
                            val cur = atan2(change.position.y - c.y, change.position.x - c.x)
                            var diff = cur - lastTouchAngle
                            while (diff > PI) diff -= (2 * PI).toFloat()
                            while (diff < -PI) diff += (2 * PI).toFloat()
                            lastTouchAngle = cur
                            val degDelta = Math.toDegrees(diff.toDouble()).toFloat() * sensitivity * 1.15f
                            onWheelDeltaDeg(degDelta)
                        }
                    )
                }
        ) {
            val r = size.minDimension * 0.44f
            val c = center

            // Outer translucent backing halo
            drawCircle(Color(0x55070C14), radius = r + 14f, center = c)
            drawCircle(ringColor.copy(alpha = 0.35f), radius = r + 10f, center = c, style = Stroke(width = 4f))

            // Turn-progress arc showing full 2.7 turns ratio
            val sweep = (wheelAngleDeg / maxAngleDeg) * 180f
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(c.x - r - 10f, c.y - r - 10f),
                size = androidx.compose.ui.geometry.Size((r + 10f) * 2f, (r + 10f) * 2f),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )

            // Coach target angle tick marker
            if (targetAngleDeg != null) {
                val targetSweep = (targetAngleDeg / maxAngleDeg) * 180f - 90f
                val rad = Math.toRadians(targetSweep.toDouble())
                val tx = c.x + kotlin.math.cos(rad).toFloat() * (r + 10f)
                val ty = c.y + kotlin.math.sin(rad).toFloat() * (r + 10f)
                drawCircle(EmeraldSafe, radius = 8f, center = Offset(tx, ty))
            }

            // Rotating wheel body
            rotate(wheelAngleDeg, pivot = c) {
                drawCircle(Color(0xEE182130), radius = r, center = c, style = Stroke(width = 24f))
                drawCircle(Color(0xFF475569), radius = r, center = c, style = Stroke(width = 2f))
                // Grip ribs
                drawLine(Color(0xEE1E293B), Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 16f)
                drawLine(Color(0xEE1E293B), c, Offset(c.x, c.y + r), strokeWidth = 16f)
                // Bright top-center stripe
                drawLine(CyanPrimary, Offset(c.x, c.y - r - 12f), Offset(c.x, c.y - r + 12f), strokeWidth = 7f, cap = StrokeCap.Round)
                // Center horn hub
                drawCircle(Brush.radialGradient(listOf(Color(0xFF1E293B), Color(0xFF0A0F18)), center = c, radius = r * 0.34f), radius = r * 0.34f, center = c)
                drawCircle(ringColor, radius = r * 0.28f, center = c, style = Stroke(width = 2.5f))
            }
        }

        // Center tap target to instant-straighten wheels!
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable { onCenterTap() }
                .testTag("center_wheel_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${wheelAngleDeg.toInt()}°",
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = TextPrimary
            )
        }
    }
}

/**
 * Alternative horizontal steering slider/joystick for players who prefer thumb sliding.
 */
@Composable
fun SteeringJoystickControl(
    wheelAngleDeg: Float,
    maxAngleDeg: Float,
    targetAngleDeg: Float?,
    opacity: Float,
    onSetAbsoluteDeg: (Float) -> Unit,
    onDragActiveChange: (Boolean) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = (wheelAngleDeg / maxAngleDeg).coerceIn(-1f, 1f)
    Column(
        modifier = modifier
            .width(190.dp)
            .alpha(opacity)
            .clip(RoundedCornerShape(18.dp))
            .background(SlateGlass)
            .border(1.5.dp, Color(0x4438BDF8), RoundedCornerShape(18.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("L", fontFamily = MonoFont, fontSize = 11.sp, color = TextSecondary)
            Text("${wheelAngleDeg.toInt()}°", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CyanPrimary)
            Text("R", fontFamily = MonoFont, fontSize = 11.sp, color = TextSecondary)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(ObsidianBg)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { onDragActiveChange(true) },
                        onDragEnd = { onDragActiveChange(false) },
                        onDragCancel = { onDragActiveChange(false) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val xNorm = ((change.position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                            onSetAbsoluteDeg(xNorm * maxAngleDeg)
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackY = size.height * 0.5f
                drawLine(Color(0xFF334155), Offset(20f, trackY), Offset(size.width - 20f, trackY), 6f, cap = StrokeCap.Round)
                drawLine(CyanPrimary.copy(alpha = 0.5f), Offset(size.width * 0.5f, 8f), Offset(size.width * 0.5f, size.height - 8f), 2f)
                if (targetAngleDeg != null) {
                    val tn = (targetAngleDeg / maxAngleDeg).coerceIn(-1f, 1f)
                    val tx = size.width * 0.5f + tn * (size.width * 0.5f - 24f)
                    drawCircle(EmeraldSafe, radius = 7f, center = Offset(tx, trackY))
                }
                val kx = size.width * 0.5f + norm * (size.width * 0.5f - 24f)
                drawCircle(CyanPrimary, radius = 18f, center = Offset(kx, trackY))
                drawCircle(ObsidianBg, radius = 7f, center = Offset(kx, trackY))
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E293B))
                .clickable { onCenterTap() }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Center wheels", tint = CyanPrimary, modifier = Modifier.size(14.dp))
                Text("CENTER", fontFamily = MonoFont, fontSize = 10.sp, color = TextPrimary)
            }
        }
    }
}

/**
 * Tactile P / R / N / D Gear Selector with visual rejection pulse when interlock prevents shift.
 */
@Composable
fun GearSelectorStrip(
    activeGear: Gear,
    rejectedFlash: Boolean,
    opacity: Float,
    onSelectGear: (Gear) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .alpha(opacity)
            .clip(RoundedCornerShape(16.dp))
            .background(SlateGlass)
            .border(
                width = if (rejectedFlash) 2.dp else 1.2.dp,
                color = if (rejectedFlash) CoralDanger else Color(0x4094B8E8),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Gear.entries.forEach { g ->
            val selected = g == activeGear
            val bg = when {
                !selected -> Color.Transparent
                g == Gear.R -> AmberReverse
                g == Gear.D -> CyanPrimary
                g == Gear.P -> EmeraldSafe
                else -> Color(0xFF64748B)
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectGear(g) }
                    .testTag("gear_${g.label.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = g.label,
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = if (selected) ObsidianBg else TextSecondary
                )
            }
        }
    }
}

/**
 * Touch-hold progressive Throttle & Brake pedals using raw MotionEvent for reliable multi-touch
 * while steering with the other thumb simultaneously!
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PedalsCluster(
    opacity: Float,
    onBrakeChange: (Float) -> Unit,
    onThrottleChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var brakeDown by remember { mutableStateOf(false) }
    var gasDown by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.alpha(opacity),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // BRAKE pedal (wide, ergonomic)
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(82.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (brakeDown) CoralDanger else Color(0xCC241518))
                .border(2.dp, if (brakeDown) Color(0xFFFCA5A5) else CoralDanger.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .pointerInteropFilter { ev ->
                    when (ev.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN,
                        android.view.MotionEvent.ACTION_MOVE -> {
                            if (ev.x < -40f || ev.y < -40f || ev.x > 260f || ev.y > 340f) {
                                brakeDown = false; onBrakeChange(0f); return@pointerInteropFilter true
                            }
                            brakeDown = true
                            val pressure = (1f - (ev.y / 220f)).coerceIn(0.35f, 1.0f)
                            onBrakeChange(pressure)
                        }
                        android.view.MotionEvent.ACTION_UP,
                        android.view.MotionEvent.ACTION_POINTER_UP,
                        android.view.MotionEvent.ACTION_OUTSIDE,
                        android.view.MotionEvent.ACTION_CANCEL -> {
                            brakeDown = false
                            onBrakeChange(0f)
                        }
                    }
                    true
                }
                .testTag("brake_pedal"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("BRAKE", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                Spacer(Modifier.height(6.dp))
                repeat(3) {
                    Box(
                        Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .padding(vertical = 0.dp)
                            .background(Color.White.copy(alpha = if (brakeDown) 0.9f else 0.35f), RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        // GAS pedal (taller)
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(104.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (gasDown) EmeraldSafe else Color(0xCC0D231C))
                .border(2.dp, if (gasDown) Color(0xFF6EE7B7) else EmeraldSafe.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .pointerInteropFilter { ev ->
                    when (ev.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN,
                        android.view.MotionEvent.ACTION_MOVE -> {
                            if (ev.x < -40f || ev.y < -40f || ev.x > 240f || ev.y > 400f) {
                                gasDown = false; onThrottleChange(0f); return@pointerInteropFilter true
                            }
                            gasDown = true
                            val pressure = (1f - (ev.y / 260f)).coerceIn(0.28f, 1.0f)
                            onThrottleChange(pressure)
                        }
                        android.view.MotionEvent.ACTION_UP,
                        android.view.MotionEvent.ACTION_POINTER_UP,
                        android.view.MotionEvent.ACTION_OUTSIDE,
                        android.view.MotionEvent.ACTION_CANCEL -> {
                            gasDown = false
                            onThrottleChange(0f)
                        }
                    }
                    true
                }
                .testTag("gas_pedal"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("GAS", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                Spacer(Modifier.height(8.dp))
                repeat(4) {
                    Box(
                        Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = if (gasDown) 0.9f else 0.35f), RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.height(5.dp))
                }
            }
        }
    }
}

/**
 * Alternative Two-Button Direct Drive Controls (FWD / REV) replacing gears, creep, and pedals!
 * Press duration smoothly ramps speed; releasing stops immediately/firmly per user setting.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TwoButtonDirectCluster(
    powerRatio: Float, // -1..+1
    showPowerBar: Boolean,
    opacity: Float,
    onFwdChange: (Boolean) -> Unit,
    onRevChange: (Boolean) -> Unit,
    onBrakeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var fwdHeld by remember { mutableStateOf(false) }
    var revHeld by remember { mutableStateOf(false) }
    var brakeHeld by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.alpha(opacity),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showPowerBar) {
            val pct = abs(powerRatio).coerceIn(0f, 1f)
            val barCol = if (powerRatio >= 0f) CyanPrimary else AmberReverse
            Box(
                modifier = Modifier
                    .width(152.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x99070C14))
                    .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(4.dp))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(pct)
                        .background(barCol)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (revHeld) AmberReverse else Color(0xCC2C1E06))
                    .border(2.dp, AmberReverse, RoundedCornerShape(18.dp))
                    .pointerInteropFilter { ev ->
                        when (ev.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> { revHeld = true; onRevChange(true) }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_POINTER_UP, android.view.MotionEvent.ACTION_OUTSIDE, android.view.MotionEvent.ACTION_CANCEL -> { revHeld = false; onRevChange(false) }
                        }
                        true
                    }
                    .testTag("two_btn_rev"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Reverse", tint = if (revHeld) ObsidianBg else AmberReverse, modifier = Modifier.size(30.dp))
                    Text("REV", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (revHeld) ObsidianBg else TextPrimary)
                }
            }


            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (brakeHeld) CoralDanger else Color(0xCC241518))
                    .border(2.dp, CoralDanger, RoundedCornerShape(18.dp))
                    .pointerInteropFilter { ev ->
                        when (ev.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> { brakeHeld = true; onBrakeChange(true) }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_POINTER_UP, android.view.MotionEvent.ACTION_OUTSIDE, android.view.MotionEvent.ACTION_CANCEL -> { brakeHeld = false; onBrakeChange(false) }
                        }
                        true
                    }
                    .testTag("two_btn_brake"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("STOP", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (brakeHeld) Color.White else CoralDanger)
                    Text("BRAKE", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (brakeHeld) Color.White else TextPrimary)
                }
            }

            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (fwdHeld) CyanPrimary else Color(0xCC0C2836))
                    .border(2.dp, CyanPrimary, RoundedCornerShape(18.dp))
                    .pointerInteropFilter { ev ->
                        when (ev.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> { fwdHeld = true; onFwdChange(true) }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_POINTER_UP, android.view.MotionEvent.ACTION_OUTSIDE, android.view.MotionEvent.ACTION_CANCEL -> { fwdHeld = false; onFwdChange(false) }
                        }
                        true
                    }
                    .testTag("two_btn_fwd"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Forward", tint = if (fwdHeld) ObsidianBg else CyanPrimary, modifier = Modifier.size(30.dp))
                    Text("FWD", fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (fwdHeld) ObsidianBg else TextPrimary)
                }
            }
        }
    }
}
