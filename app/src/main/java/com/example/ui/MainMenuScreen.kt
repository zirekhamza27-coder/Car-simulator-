package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.DailyRewardSchedule
import com.example.data.DailyRewardStatus
import com.example.data.FreeRoamMapId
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
    onSwitchMap: (FreeRoamMapId) -> Unit,
    onOpenDailyReward: () -> Unit,
    onClaimDailyReward: () -> Unit,
    onDismissDailyReward: () -> Unit,
    onStartDrift: () -> Unit,
    onOpenGarage: () -> Unit,
    onToggleSound: () -> Unit,
    onSignOut: () -> Unit = {}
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
                        border = BorderStroke(
                            1.dp,
                            if (uiState.cloudSynced) ParkEmerald.copy(alpha = 0.55f) else TurboCyan.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.cloudSynced) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                contentDescription = null,
                                tint = if (uiState.cloudSynced) ParkEmerald else TurboCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = (if (uiState.cloudSynced) "BULUT • " else "EŞİTLENİYOR • ") +
                                    uiState.userDisplayName.substringBefore(" ").take(12),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.cloudSynced) ParkEmerald else TurboCyan
                            )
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
                        color = if (uiState.dailyRewardStatus.canClaim) CashGold.copy(alpha = 0.22f) else Color(0xCC171E2A),
                        shape = CircleShape,
                        border = BorderStroke(
                            if (uiState.dailyRewardStatus.canClaim) 1.5.dp else 1.dp,
                            if (uiState.dailyRewardStatus.canClaim) CashGold else AsphaltBorder
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onOpenDailyReward,
                                modifier = Modifier.testTag("btn_daily_reward")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CardGiftcard,
                                    contentDescription = "Günlük Ödül",
                                    tint = if (uiState.dailyRewardStatus.canClaim) CashGold else TextSecondary
                                )
                            }
                            if (uiState.dailyRewardStatus.canClaim) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(RedlineCrimson)
                                )
                            }
                        }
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
                    Surface(
                        color = Color(0xCC171E2A),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, AsphaltBorder)
                    ) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("btn_sign_out")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Çıkış Yap",
                                tint = TextSecondary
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

                // RIGHT: Map Selector + 2x2 Mode Selection Grid
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    // Active Free-Roam City Switcher Bar (Yavuzeli / Gaziantep)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FreeRoamMapId.entries.forEach { mapId ->
                            val selected = uiState.activeFreeRoamMap == mapId
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSwitchMap(mapId) }
                                    .testTag("btn_map_select_${mapId.name.lowercase()}"),
                                color = if (selected) TurboCyan.copy(alpha = 0.22f) else Color(0xCC141B26),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) TurboCyan else AsphaltBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = null,
                                        tint = if (selected) TurboCyan else TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = mapId.shortLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) TextPrimary else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            subtitle = uiState.activeFreeRoamMap.title,
                            icon = Icons.Default.Map,
                            accent = TurboCyan,
                            onClick = onStartFreeRoam,
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("btn_mode_freeroam")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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

        if (uiState.showDailyRewardDialog) {
            DailyRewardDialog(
                status = uiState.dailyRewardStatus,
                onClaim = onClaimDailyReward,
                onDismiss = onDismissDailyReward
            )
        }
    }
}

@Composable
private fun DailyRewardDialog(
    status: DailyRewardStatus,
    onClaim: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC805070B))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5121824),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, CashGold.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CashGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CardGiftcard, null, tint = CashGold, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("GÜNLÜK PARA ÖDÜLÜ", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                text = "Seri: ${status.currentStreak}/7 gün",
                                style = MaterialTheme.typography.labelSmall,
                                color = TurboCyan
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFF232C3C),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .testTag("btn_close_daily_reward")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextPrimary)
                        }
                    }
                }

                if (status.streakWasReset) {
                    Surface(
                        color = RedlineCrimson.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RedlineCrimson.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "1 gün ara verdin, günlük seri sıfırlandı! Gün 1 ödülünü tekrar al.",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFF8A9A),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyRewardSchedule.rewards.forEachIndexed { index, reward ->
                        val dayNum = index + 1
                        val isClaimed = if (status.canClaim) {
                            dayNum <= status.currentStreak
                        } else {
                            dayNum <= status.currentStreak
                        }
                        val isTodayTarget = status.canClaim && dayNum == status.nextDayNumber
                        val borderColor = when {
                            isTodayTarget -> CashGold
                            isClaimed -> ParkEmerald
                            else -> AsphaltBorder
                        }
                        val bgColor = when {
                            isTodayTarget -> CashGold.copy(alpha = 0.2f)
                            isClaimed -> ParkEmerald.copy(alpha = 0.14f)
                            else -> Color(0xFF1A2230)
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            color = bgColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (isTodayTarget) 1.8.dp else 1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "G$dayNum",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isTodayTarget) CashGold else if (isClaimed) ParkEmerald else TextSecondary
                                )
                                Icon(
                                    imageVector = if (isClaimed) Icons.Default.CheckCircle else Icons.Default.CardGiftcard,
                                    contentDescription = null,
                                    tint = when {
                                        isClaimed -> ParkEmerald
                                        isTodayTarget -> CashGold
                                        else -> TextSecondary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = formatCash(reward),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = if (isTodayTarget) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isTodayTarget) TextPrimary else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (status.canClaim) {
                    Button(
                        onClick = onClaim,
                        colors = ButtonDefaults.buttonColors(containerColor = CashGold, contentColor = CarbonBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_claim_daily_reward")
                    ) {
                        Text(
                            text = "ÖDÜLÜ AL (+${formatCash(status.rewardCash)})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else {
                    Text(
                        text = "Bugünkü ödül alındı, yarın tekrar gel!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParkEmerald
                    )
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_daily_done")
                    ) {
                        Text("TAMAM", color = TextPrimary, fontWeight = FontWeight.Bold)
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
                .padding(12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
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
