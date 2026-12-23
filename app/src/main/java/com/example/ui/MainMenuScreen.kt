package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.formatCash
import com.example.game.CarRenderer.drawDetailedCar
import com.example.game.VfxEngine
import com.example.game.WorldRenderer.drawExhaustFlames
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    uiState: MainUiState,
    onOpenLevels: () -> Unit,
    onStartFreeRoam: () -> Unit,
    onStartDrift: () -> Unit,
    onOpenGarage: () -> Unit,
    onToggleSound: () -> Unit
) {
    val carSpec = uiState.selectedCarSpec
    val tuning = uiState.selectedCarTuning
    val completedLevels = uiState.levelRecords.values.count { it.completed }
    val totalStars = uiState.levelRecords.values.sumOf { it.bestStars }

    Box(modifier = Modifier.fillMaxSize().background(CarbonBlack)) {
        // Dramatic cinematic underground garage photo backdrop
        Image(
            painter = painterResource(id = R.drawable.img_menu_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.62f
        )

        // Moody gradient scrim for crisp UI legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xCC0A0D12),
                            Color(0x550A0D12),
                            Color(0xDD0A0D12),
                            Color(0xFA0A0D12)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWide = maxWidth > maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar: Offline badge + Cash + Sound toggle
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 900.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xCC171E2A),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ParkEmerald.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = ParkEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.offline_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = ParkEmerald
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xCC171E2A),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, CashGold.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = formatCash(uiState.profile.cash),
                                style = MaterialTheme.typography.labelLarge,
                                color = CashGold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            color = Color(0xCC171E2A),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, AsphaltBorder)
                        ) {
                            IconButton(
                                onClick = onToggleSound,
                                modifier = Modifier.testTag("menu_sound_toggle")
                            ) {
                                Icon(
                                    imageVector = if (uiState.profile.soundEnabled) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = "Ses",
                                    tint = if (uiState.profile.soundEnabled) TurboCyan else TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Title Hero
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ASFALT PRO",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (isWide) 40.sp else 46.sp,
                            letterSpacing = 3.sp
                        ),
                        color = TextPrimary
                    )
                    Text(
                        text = "PARK • DRİFT • ALEV EGZOZ",
                        style = MaterialTheme.typography.labelMedium,
                        color = NitroOrange
                    )
                }

                // Live Interactive Car Showcase shooting idle backfire flames!
                LiveMenuCarStage(
                    carSpec = carSpec,
                    tuning = tuning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .height(if (isWide) 150.dp else 210.dp)
                        .testTag("menu_car_showcase")
                )

                // Active car pill + quick progress stats
                Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xCC171E2A),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AsphaltBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DirectionsCar, null, tint = NitroOrange, modifier = Modifier.size(18.dp))
                            Column {
                                Text(carSpec.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "${carSpec.effectiveHorsepower(tuning.engineLevel, tuning.turboLevel)} HP • ${tuning.exhaustType.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStatBadge(
                            icon = Icons.Default.Star,
                            value = "$totalStars/30",
                            tint = CashGold
                        )
                        MiniStatBadge(
                            icon = Icons.Default.LocalParking,
                            value = "$completedLevels/10",
                            tint = ParkEmerald
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Mode Cards Grid (2x2 for both phone & tablet/landscape)
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_parking),
                            subtitle = stringResource(R.string.menu_play_parking_sub),
                            icon = Icons.Default.LocalParking,
                            accent = ParkEmerald,
                            onClick = onOpenLevels,
                            modifier = Modifier.weight(1f).testTag("btn_mode_parking")
                        )
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_freeroam),
                            subtitle = stringResource(R.string.menu_play_freeroam_sub),
                            icon = Icons.Default.Map,
                            accent = TurboCyan,
                            onClick = onStartFreeRoam,
                            modifier = Modifier.weight(1f).testTag("btn_mode_freeroam")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_drift),
                            subtitle = stringResource(R.string.menu_play_drift_sub),
                            icon = Icons.Default.LocalFireDepartment,
                            accent = RedlineCrimson,
                            onClick = onStartDrift,
                            modifier = Modifier.weight(1f).testTag("btn_mode_drift")
                        )
                        MenuModeCard(
                            title = stringResource(R.string.menu_garage),
                            subtitle = stringResource(R.string.menu_garage_sub),
                            icon = Icons.Default.Build,
                            accent = NitroOrange,
                            onClick = onOpenGarage,
                            modifier = Modifier.weight(1f).testTag("btn_mode_garage")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatBadge(icon: ImageVector, value: String, tint: Color) {
    Surface(
        color = Color(0xCC171E2A),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Text(value, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
    }
}

@Composable
private fun MenuModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = Color(0xE0141A24),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LiveMenuCarStage(
    carSpec: CarSpec,
    tuning: CarTuning,
    modifier: Modifier = Modifier
) {
    val vfx = remember { VfxEngine() }
    var animTime by remember { mutableFloatStateOf(0f) }
    var burstTimer by remember { mutableFloatStateOf(0.5f) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(carSpec.id, tuning.flamePreset, tuning.exhaustType, tuning.backfireLevel) {
        vfx.clear()
        burstTimer = 0.4f
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                animTime += dt
                burstTimer -= dt
                if (burstTimer <= 0f) {
                    burstTimer = 1.65f + (Math.random().toFloat() * 1.1f)
                    val scale = tuning.exhaustType.flameScale * 0.92f
                    val halfL = carSpec.length * 0.5f + 4f
                    val halfW = carSpec.width * 0.5f
                    val offsets = when (tuning.exhaustType.tipCount) {
                        1 -> listOf(halfW * 0.48f)
                        2 -> listOf(-halfW * 0.46f, halfW * 0.46f)
                        else -> listOf(-halfW * 0.58f, -halfW * 0.32f, halfW * 0.32f, halfW * 0.58f)
                    }
                    offsets.forEach { lat ->
                        vfx.emitBackfireBurst(-halfL, lat, PI.toFloat(), tuning.flamePreset, scale, bigGunshot = true)
                    }
                }
                vfx.update(dt, false)
                frameTick++
            }
        }
    }

    Canvas(
        modifier = modifier.clickable {
            // Tap the car on the menu to shoot flames immediately!
            burstTimer = 0f
        }
    ) {
        // Read frameTick to drive redraw at 60fps
        val _tick = frameTick
        val cx = size.width * 0.56f
        val cy = size.height * 0.52f
        val scale = (minOf(size.width / 250f, size.height / 120f)).coerceIn(1.5f, 2.7f)
        val sway = sin(animTime * 1.1f) * 3f

        // Spotlight floor halo
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (tuning.hasNeon) tuning.neonColor else NitroOrange).copy(alpha = 0.25f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = 180f
            ),
            topLeft = Offset(cx - 170f, cy - 60f),
            size = androidx.compose.ui.geometry.Size(340f, 120f)
        )

        drawContext.canvas.save()
        drawContext.canvas.translate(cx, cy + sway)
        drawContext.canvas.scale(scale, scale)

        // Exhaust glow bounce
        if (vfx.exhaustFlashIntensity > 0.04f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(vfx.exhaustFlashColor).copy(alpha = (0.45f * vfx.exhaustFlashIntensity).coerceAtMost(0.6f)),
                        Color.Transparent
                    ),
                    center = Offset(vfx.exhaustFlashX, vfx.exhaustFlashY),
                    radius = 90f
                ),
                radius = 90f,
                center = Offset(vfx.exhaustFlashX, vfx.exhaustFlashY)
            )
        }

        drawDetailedCar(
            x = 0f,
            y = 0f,
            angleRad = 0f,
            spec = carSpec,
            tuning = tuning,
            wheelAngleRad = cos(animTime * 0.9f) * 0.16f,
            headlightsOn = true,
            exhaustHeat = vfx.exhaustFlashIntensity.coerceIn(0f, 1f),
            isNight = true
        )
        drawExhaustFlames(vfx)
        drawContext.canvas.restore()
    }
}
