package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Gear
import com.example.data.HudTelemetry
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlin.math.atan2

/**
 * Tactile multi-touch hold control surface (tracks independent fingers cleanly
 * so players can steer + gas + handbrake + blast exhaust flames simultaneously!).
 */
@Composable
fun HoldControlButton(
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color(0xCC161E2B),
    activeColor: Color = NitroOrange,
    borderColor: Color = AsphaltBorder,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    content: @Composable (isPressed: Boolean) -> Unit
) {
    var pressed by remember { mutableFloatStateOf(0f) }
    val isDown = pressed > 0.5f

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isDown) activeColor.copy(alpha = 0.85f) else color)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = 1f
                    onPressedChange(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        pressed = 0f
                        onPressedChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
            shape = shape,
            border = BorderStroke(if (isDown) 2.5.dp else 1.5.dp, if (isDown) Color.White else borderColor)
        ) {
            Box(contentAlignment = Alignment.Center) {
                content(isDown)
            }
        }
    }
}

/** Realistic draggable rotary Steering Wheel with auto return-to-center. */
@Composable
fun SteeringWheelControl(
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 132.dp
) {
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .testTag("steering_wheel_control")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    var lastAngle = atan2(down.position.y - cy, down.position.x - cx)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ptr = event.changes.firstOrNull { it.pressed } ?: break
                            val curAngle = atan2(ptr.position.y - cy, ptr.position.x - cx)
                            var delta = Math.toDegrees((curAngle - lastAngle).toDouble()).toFloat()
                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f
                            lastAngle = curAngle
                            wheelAngleDeg = (wheelAngleDeg + delta * 1.15f).coerceIn(-125f, 125f)
                            onSteerChange((wheelAngleDeg / 125f).coerceIn(-1f, 1f))
                            ptr.consume()
                        }
                    } finally {
                        wheelAngleDeg = 0f
                        onSteerChange(0f)
                    }
                }
            }
    ) {
        val radius = size.minDimension * 0.44f
        val center = Offset(size.width * 0.5f, size.height * 0.5f)

        // Subtle dark backing pad
        drawCircle(color = Color(0xAA0A0D12), radius = radius + 8f, center = center)

        rotate(degrees = wheelAngleDeg, pivot = center) {
            // Outer grip rim
            drawCircle(
                color = Color(0xFF283242),
                radius = radius,
                center = center,
                style = Stroke(width = 20f)
            )
            // Accent top center race stripe
            drawArc(
                color = NitroOrange,
                startAngle = -102f,
                sweepAngle = 24f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 21f, cap = StrokeCap.Butt)
            )
            // Spokes
            drawLine(
                color = Color(0xFF3E4C63),
                start = Offset(center.x - radius + 8f, center.y),
                end = Offset(center.x + radius - 8f, center.y),
                strokeWidth = 14f
            )
            drawLine(
                color = Color(0xFF3E4C63),
                start = center,
                end = Offset(center.x, center.y + radius - 8f),
                strokeWidth = 14f
            )
            // Center airbag hub
            drawCircle(color = Color(0xFF151C26), radius = radius * 0.34f, center = center)
            drawCircle(
                color = NitroOrange.copy(alpha = 0.85f),
                radius = radius * 0.34f,
                center = center,
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
fun ButtonSteeringControls(
    onLeftChange: (Boolean) -> Unit,
    onRightChange: (Boolean) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HoldControlButton(
            onPressedChange = onLeftChange,
            modifier = Modifier.size(width = 72.dp, height = 74.dp).testTag("steer_left_btn"),
            activeColor = TurboCyan
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Sol", tint = Color.White, modifier = Modifier.size(42.dp))
        }
        HoldControlButton(
            onPressedChange = onRightChange,
            modifier = Modifier.size(width = 72.dp, height = 74.dp).testTag("steer_right_btn"),
            activeColor = TurboCyan
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sağ", tint = Color.White, modifier = Modifier.size(42.dp))
        }
    }
}

@Composable
fun GearSelectorBar(
    currentGear: Gear,
    onSelectGear: (Gear) -> Unit
) {
    Surface(
        color = Color(0xCC0D121A),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AsphaltBorder)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(Gear.PARK, Gear.REVERSE, Gear.NEUTRAL, Gear.DRIVE).forEach { g ->
                val selected = g == currentGear
                val col = when (g) {
                    Gear.PARK -> NitroOrange
                    Gear.REVERSE -> RedlineCrimson
                    Gear.NEUTRAL -> TextSecondary
                    Gear.DRIVE -> ParkEmerald
                }
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) col.copy(alpha = 0.9f) else Color.Transparent)
                        .clickable { onSelectGear(g) }
                        .testTag("gear_${g.label}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = g.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) CarbonBlack else TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun CompactTachometerHud(telemetry: HudTelemetry, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xCC0C1118),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, AsphaltBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Arc RPM Gauge
            Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 7f, cap = StrokeCap.Round)
                    val rpmNorm = (telemetry.rpm / telemetry.maxRpm).coerceIn(0f, 1f)
                    drawArc(
                        color = Color(0xFF283242),
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(ParkEmerald, NitroOrange, RedlineCrimson)
                        ),
                        startAngle = 140f,
                        sweepAngle = 260f * rpmNorm,
                        useCenter = false,
                        style = stroke
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${telemetry.speedKmh}",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = TextPrimary
                    )
                    Text("KM/H", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TextSecondary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (telemetry.gear == Gear.DRIVE) "D${telemetry.forwardGearNum}" else telemetry.gear.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (telemetry.gear == Gear.REVERSE) RedlineCrimson else ParkEmerald
                )
                Text(
                    text = "BOOST ${"%.1f".format(telemetry.boostPsi)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TurboCyan
                )
                // NOS bar
                Box(
                    modifier = Modifier
                        .width(66.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF253042))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(telemetry.nosAmount.coerceIn(0f, 1f))
                            .height(6.dp)
                            .background(TurboCyan)
                    )
                }
            }
        }
    }
}

@Composable
fun PedalControlsCluster(
    onGasChange: (Boolean) -> Unit,
    onBrakeChange: (Boolean) -> Unit,
    onHandbrakeChange: (Boolean) -> Unit,
    onNosChange: (Boolean) -> Unit,
    onRevBlastChange: (Boolean) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // NOS & HUGE EXHAUST FLAME BUTTON column
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HoldControlButton(
                onPressedChange = onNosChange,
                modifier = Modifier.size(56.dp).testTag("btn_nos"),
                activeColor = TurboCyan,
                borderColor = TurboCyan.copy(alpha = 0.7f),
                shape = RoundedCornerShape(50)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Bolt, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("NOS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = Color.White)
                }
            }
            HoldControlButton(
                onPressedChange = onRevBlastChange,
                modifier = Modifier.size(62.dp).testTag("btn_exhaust_flame"),
                color = Color(0xDD4A1806),
                activeColor = NitroOrange,
                borderColor = NitroOrange,
                shape = RoundedCornerShape(50)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LocalFireDepartment, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(24.dp))
                    Text("ALEV", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = Color.White)
                }
            }
        }

        // Brake + Handbrake column
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldControlButton(
                onPressedChange = onHandbrakeChange,
                modifier = Modifier.size(width = 62.dp, height = 52.dp).testTag("btn_handbrake"),
                activeColor = RedlineCrimson,
                borderColor = RedlineCrimson.copy(alpha = 0.7f)
            ) {
                Text("DRİFT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
            }
            HoldControlButton(
                onPressedChange = onBrakeChange,
                modifier = Modifier.size(width = 62.dp, height = 74.dp).testTag("btn_brake"),
                activeColor = RedlineCrimson
            ) {
                Text("FREN", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
            }
        }

        // Big Gas Pedal
        HoldControlButton(
            onPressedChange = onGasChange,
            modifier = Modifier.size(width = 74.dp, height = 134.dp).testTag("btn_gas"),
            color = Color(0xDD162920),
            activeColor = ParkEmerald,
            borderColor = ParkEmerald.copy(alpha = 0.8f)
        ) {
            Text("GAZ", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
        }
    }
}

@Composable
fun QuickHudIconChip(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) activeColor.copy(alpha = 0.25f) else Color(0xB80E141E))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) activeColor else TextSecondary,
            modifier = Modifier.size(21.dp)
        )
    }
}

/** Smooth 360° virtual thumb joystick for walking & sprinting on foot. */
@Composable
fun WalkingJoystickControl(
    onMoveChange: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 132.dp
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .testTag("walk_joystick_control")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxR = minOf(size.width, size.height).toFloat() * 0.34f
                    fun updateKnob(pos: Offset) {
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = kotlin.math.hypot(dx, dy)
                        val clamped = if (dist > maxR) maxR / dist else 1f
                        knobX = dx * clamped
                        knobY = dy * clamped
                        onMoveChange(knobX / maxR, -(knobY / maxR))
                    }
                    updateKnob(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ptr = event.changes.firstOrNull { it.pressed } ?: break
                            updateKnob(ptr.position)
                            ptr.consume()
                        }
                    } finally {
                        knobX = 0f
                        knobY = 0f
                        onMoveChange(0f, 0f)
                    }
                }
            }
    ) {
        val radius = size.minDimension * 0.44f
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(color = Color(0x9E0B1018), radius = radius, center = center)
        drawCircle(
            color = TurboCyan.copy(alpha = 0.55f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = radius * 0.42f,
            center = center,
            style = Stroke(width = 1.5f)
        )
        val knobPos = Offset(center.x + knobX, center.y + knobY)
        drawCircle(color = TurboCyan.copy(alpha = 0.85f), radius = radius * 0.36f, center = knobPos)
        drawCircle(color = Color.White.copy(alpha = 0.65f), radius = radius * 0.36f, center = knobPos, style = Stroke(2f))
    }
}
