package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.game.Renderer3D.render3DShowroomCar
import com.example.game.VfxEngine
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlin.math.PI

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
        Image(
            painter = painterResource(id = R.drawable.img_menu_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.56f
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xC0090C12), Color(0x55090C12), Color(0xE0090C12))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ASFALT PRO 3D",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, letterSpacing = 2.sp),
                        color = TextPrimary
                    )
                    Surface(
                        color = Color(0xCC171E2A),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ParkEmerald.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.WifiOff, null, tint = ParkEmerald, modifier = Modifier.size(13.dp))
                            Text(stringResource(R.string.offline_badge), style = MaterialTheme.typography.labelSmall, color = ParkEmerald)
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniStatBadge(Icons.Default.Star, "$totalStars/30", CashGold)
                    MiniStatBadge(Icons.Default.LocalParking, "$completedLevels/10", ParkEmerald)
                    Surface(
                        color = Color(0xCC171E2A),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, CashGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = formatCash(uiState.profile.cash),
                            style = MaterialTheme.typography.labelLarge,
                            color = CashGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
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
                                imageVector = if (uiState.profile.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Ses",
                                tint = if (uiState.profile.soundEnabled) TurboCyan else TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Landscape Split Content: Left = 3D Rotating Showroom Car, Right = 2x2 Mode Cards
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: Live 3D Turntable Showcase
                Column(
                    modifier = Modifier.weight(1.08f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Live3DMenuCarStage(
                        carSpec = carSpec,
                        tuning = tuning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("menu_car_showcase")
                    )

                    Surface(
                        color = Color(0xCC141B26),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AsphaltBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.DirectionsCar, null, tint = NitroOrange, modifier = Modifier.size(18.dp))
                            Text(carSpec.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "${carSpec.effectiveHorsepower(tuning.engineLevel, tuning.turboLevel)} HP",
                                style = MaterialTheme.typography.labelMedium,
                                color = TurboCyan
                            )
                        }
                    }
                }

                // RIGHT: 2x2 Mode Selection Grid
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_parking),
                            subtitle = stringResource(R.string.menu_play_parking_sub),
                            icon = Icons.Default.LocalParking,
                            accent = ParkEmerald,
                            onClick = onOpenLevels,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("btn_mode_parking")
                        )
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_freeroam),
                            subtitle = stringResource(R.string.menu_play_freeroam_sub),
                            icon = Icons.Default.Map,
                            accent = TurboCyan,
                            onClick = onStartFreeRoam,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("btn_mode_freeroam")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuModeCard(
                            title = stringResource(R.string.menu_play_drift),
                            subtitle = stringResource(R.string.menu_play_drift_sub),
                            icon = Icons.Default.LocalFireDepartment,
                            accent = RedlineCrimson,
                            onClick = onStartDrift,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("btn_mode_drift")
                        )
                        MenuModeCard(
                            title = stringResource(R.string.menu_garage),
                            subtitle = stringResource(R.string.menu_garage_sub),
                            icon = Icons.Default.Build,
                            accent = NitroOrange,
                            onClick = onOpenGarage,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("btn_mode_garage")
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
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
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
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = Color(0xDC131924),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.20f), Color.Transparent)))
                .padding(14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Live3DMenuCarStage(
    carSpec: CarSpec,
    tuning: CarTuning,
    modifier: Modifier = Modifier
) {
    val vfx = remember { VfxEngine() }
    var orbitAngle by remember { mutableFloatStateOf(0.55f) }
    var burstTimer by remember { mutableFloatStateOf(1.2f) }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                orbitAngle += dt * 0.42f
                burstTimer -= dt
                if (burstTimer <= 0f) {
                    burstTimer = 2.6f
                    val halfL = carSpec.length * 0.5f + 3f
                    vfx.emitBackfireBurst(-halfL, 9f, PI.toFloat(), tuning.flamePreset, tuning.exhaustType.flameScale * 0.85f, bigGunshot = false)
                    if (tuning.exhaustType.tipCount >= 2) {
                        vfx.emitBackfireBurst(-halfL, -9f, PI.toFloat(), tuning.flamePreset, tuning.exhaustType.flameScale * 0.85f, bigGunshot = false)
                    }
                }
                vfx.update(dt, false)
                frameTick++
            }
        }
    }

    Canvas(modifier = modifier.clickable { burstTimer = 0f }) {
        val _tick = frameTick
        render3DShowroomCar(
            spec = carSpec,
            tuning = tuning,
            orbitAngleRad = orbitAngle,
            vfx = vfx,
            isNight = true,
            zoomFactor = 1.05f
        )
    }
}
