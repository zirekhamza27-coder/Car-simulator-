package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CarCatalog
import com.example.data.CarTuning
import com.example.data.ExhaustType
import com.example.data.FlamePreset
import com.example.data.PaintFinish
import com.example.data.RimStyle
import com.example.data.SpoilerType
import com.example.data.formatCash
import com.example.game.GameAudioEngine
import com.example.game.Renderer3D.render3DShowroomCar
import com.example.game.VfxEngine
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.AsphaltSurfaceHigh
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlinx.coroutines.delay
import kotlin.math.PI

private enum class GarageTab(val label: String) {
    PAINT("Boya"),
    EXHAUST("Egzoz"),
    BODY("Görünüm"),
    NEON("Neon"),
    PERF("Motor")
}

@Composable
fun GarageScreen(
    uiState: MainUiState,
    viewModel: GameViewModel,
    audioEngine: GameAudioEngine,
    onBack: () -> Unit
) {
    val carSpec = uiState.garageCarSpec
    val tuning = uiState.garageCarTuning
    val isEquipped = uiState.profile.selectedCarId == carSpec.id
    var activeTab by remember { mutableStateOf(GarageTab.EXHAUST) }

    val vfx = remember { VfxEngine() }
    var frameTick by remember { mutableIntStateOf(0) }
    var orbitAngle by remember { mutableFloatStateOf(0.65f) }
    var autoRotate by remember { mutableStateOf(true) }
    var blastTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(blastTrigger) {
        if (blastTrigger > 0) {
            val scale = tuning.exhaustType.flameScale * (0.62f + tuning.backfireLevel * 0.12f)
            val halfL = carSpec.length * 0.5f + 3f
            val halfW = carSpec.width * 0.5f
            val offsets = when (tuning.exhaustType.tipCount) {
                1 -> listOf(halfW * 0.48f)
                2 -> listOf(-halfW * 0.46f, halfW * 0.46f)
                else -> listOf(-halfW * 0.58f, -halfW * 0.32f, halfW * 0.32f, halfW * 0.58f)
            }
            offsets.forEach { lat ->
                vfx.emitBackfireBurst(-halfL, lat, PI.toFloat(), tuning.flamePreset, scale, bigGunshot = true)
            }
            audioEngine.backfirePower = 0.45f + tuning.backfireLevel * 0.15f
            audioEngine.triggerBackfire(1.0f)
        }
    }

    LaunchedEffect(uiState.garageMessage) {
        if (uiState.garageMessage != null) {
            delay(1700)
            viewModel.clearGarageMessage()
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                if (autoRotate) orbitAngle += dt * 0.36f
                vfx.update(dt, false)
                frameTick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF141B27), CarbonBlack)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Landscape Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("garage_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = TextPrimary)
                    }
                    Text(stringResource(R.string.garage_title), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                }
                Surface(
                    color = AsphaltCard,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CashGold.copy(alpha = 0.5f))
                ) {
                    Text(
                        formatCash(uiState.profile.cash),
                        style = MaterialTheme.typography.labelLarge,
                        color = CashGold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }

            // Landscape Split: Left = Draggable 3D Turntable Showroom, Right = Tuning Panel
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT: Live 3D Orbit Showroom
                Box(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.radialGradient(listOf(Color(0xFF232E40), Color(0xFF0C1017))))
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { autoRotate = false },
                                onHorizontalDrag = { _, dragAmount -> orbitAngle -= dragAmount * 0.012f },
                                onDragEnd = { autoRotate = true }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val _tick = frameTick
                        render3DShowroomCar(
                            spec = carSpec,
                            tuning = tuning,
                            orbitAngleRad = orbitAngle,
                            vfx = vfx,
                            isNight = true,
                            zoomFactor = 1.12f
                        )
                    }

                    Column(modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        Text(carSpec.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            "${carSpec.category} • ${carSpec.effectiveHorsepower(tuning.engineLevel, tuning.turboLevel)} HP",
                            style = MaterialTheme.typography.labelSmall,
                            color = NitroOrange
                        )
                    }

                    Text(
                        text = "Çevirmek için sürükle",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                    )

                    uiState.garageMessage?.let { msg ->
                        Surface(
                            color = ParkEmerald.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                        ) {
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = CarbonBlack, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }

                    Button(
                        onClick = { blastTrigger++ },
                        colors = ButtonDefaults.buttonColors(containerColor = NitroOrange, contentColor = CarbonBlack),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).height(48.dp).testTag("garage_test_exhaust_button")
                    ) {
                        Icon(Icons.Default.LocalFireDepartment, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.garage_test_exhaust), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }

                // RIGHT: Car Picker + Buy/Equip + Customization Tabs
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CarCatalog.cars.forEach { spec ->
                            val t = uiState.carTunings[spec.id]
                            val owned = t?.owned ?: (spec.price == 0)
                            val selected = spec.id == carSpec.id
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.selectGarageCar(spec.id) }
                                    .testTag("garage_car_${spec.id}"),
                                color = if (selected) AsphaltSurfaceHigh else AsphaltCard,
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) NitroOrange else AsphaltBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        if (owned) Icons.Default.Check else Icons.Default.Lock,
                                        null,
                                        tint = if (owned) ParkEmerald else CashGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(spec.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.buyOrSelectGarageCar() },
                        enabled = !(tuning.owned && isEquipped),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tuning.owned) ParkEmerald else CashGold,
                            contentColor = CarbonBlack,
                            disabledContainerColor = ParkEmerald.copy(alpha = 0.25f),
                            disabledContentColor = ParkEmerald
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("garage_buy_select_button")
                    ) {
                        Text(
                            text = when {
                                isEquipped && tuning.owned -> stringResource(R.string.garage_selected)
                                tuning.owned -> stringResource(R.string.garage_select)
                                else -> "${stringResource(R.string.garage_buy)} • ${formatCash(carSpec.price)}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GarageTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NitroOrange,
                                    selectedLabelColor = CarbonBlack,
                                    containerColor = AsphaltCard,
                                    labelColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("garage_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeTab) {
                            GarageTab.PAINT -> PaintTabPanel(tuning, viewModel)
                            GarageTab.EXHAUST -> ExhaustTabPanel(tuning, viewModel) { blastTrigger++ }
                            GarageTab.BODY -> BodyTabPanel(tuning, viewModel)
                            GarageTab.NEON -> NeonTabPanel(tuning, viewModel)
                            GarageTab.PERF -> PerformanceTabPanel(carSpec.effectiveHorsepower(tuning.engineLevel, tuning.turboLevel), tuning, viewModel)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PaintTabPanel(tuning: CarTuning, viewModel: GameViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CarCatalog.paints.forEach { sw ->
            val active = tuning.paintHex == sw.hex
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.setPaint(sw.hex, sw.price) },
                color = AsphaltCard,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) NitroOrange else AsphaltBorder)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(sw.hex)))
                    Text(sw.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text(if (sw.price == 0) "ÜCRETSİZ" else formatCash(sw.price), style = MaterialTheme.typography.labelSmall, color = CashGold)
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PaintFinish.entries.forEach { f ->
            FilterChip(selected = tuning.paintFinish == f, onClick = { viewModel.setPaintFinish(f) }, label = { Text(f.label) })
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { viewModel.toggleCarbonHood() },
        color = AsphaltCard,
        border = BorderStroke(1.dp, if (tuning.carbonHood) TurboCyan else AsphaltBorder)
    ) {
        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Karbon Kaput", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(if (tuning.carbonHood) "ÇIKAR" else "₺1.800", style = MaterialTheme.typography.labelLarge, color = if (tuning.carbonHood) RedlineCrimson else CashGold)
        }
    }
}

@Composable
private fun ExhaustTabPanel(tuning: CarTuning, viewModel: GameViewModel, onPreviewBlast: () -> Unit) {
    ExhaustType.entries.forEach { ex ->
        val active = tuning.exhaustType == ex
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                viewModel.setExhaust(ex)
                onPreviewBlast()
            },
            color = if (active) AsphaltSurfaceHigh else AsphaltCard,
            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) NitroOrange else AsphaltBorder)
        ) {
            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(ex.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${ex.tipCount} çıkış", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Text(if (active) "SEÇİLİ" else if (ex.price == 0) "ÜCRETSİZ" else formatCash(ex.price), style = MaterialTheme.typography.labelMedium, color = if (active) ParkEmerald else CashGold)
            }
        }
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlamePreset.entries.forEach { fp ->
            val active = tuning.flamePreset == fp
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                    viewModel.setFlamePreset(fp)
                    onPreviewBlast()
                },
                color = AsphaltCard,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Color(fp.glowHex) else AsphaltBorder)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(fp.coreHex), Color(fp.midHex), Color(fp.outerHex)))))
                    Text(fp.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }
    }
    Text("Patlama Seviyesi: ${tuning.backfireLevel}/5", style = MaterialTheme.typography.labelMedium, color = NitroOrange)
    Slider(
        value = tuning.backfireLevel.toFloat(),
        onValueChange = { viewModel.setBackfireLevel(it.toInt()) },
        onValueChangeFinished = onPreviewBlast,
        valueRange = 1f..5f,
        steps = 3,
        colors = SliderDefaults.colors(thumbColor = NitroOrange, activeTrackColor = NitroOrange)
    )
}

@Composable
private fun BodyTabPanel(tuning: CarTuning, viewModel: GameViewModel) {
    Text("Basıklık: ${(tuning.stanceDrop * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TurboCyan)
    Slider(value = tuning.stanceDrop, onValueChange = { viewModel.setStanceDrop(it) }, valueRange = 0f..1f)

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpoilerType.entries.forEach { sp ->
            val active = tuning.spoilerType == sp
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.setSpoiler(sp) },
                color = if (active) AsphaltSurfaceHigh else AsphaltCard,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) NitroOrange else AsphaltBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(sp.label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Text(if (sp.price == 0) "ÜCRETSİZ" else formatCash(sp.price), style = MaterialTheme.typography.labelSmall, color = CashGold)
                }
            }
        }
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RimStyle.entries.forEach { r ->
            val active = tuning.rimStyle == r
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.setRimStyle(r) },
                color = if (active) AsphaltSurfaceHigh else AsphaltCard,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) TurboCyan else AsphaltBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(r.label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Text(if (r.price == 0) "ÜCRETSİZ" else formatCash(r.price), style = MaterialTheme.typography.labelSmall, color = CashGold)
                }
            }
        }
    }
}

@Composable
private fun NeonTabPanel(tuning: CarTuning, viewModel: GameViewModel) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CarCatalog.neonColors.forEach { sw ->
            val active = tuning.neonHex == sw.hex
            Surface(
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.setNeon(sw.hex, sw.price) },
                color = AsphaltCard,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) TurboCyan else AsphaltBorder)
            ) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(if (sw.hex == 0L) AsphaltSurfaceHigh else Color(sw.hex)))
                    Text(sw.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text(if (sw.price == 0) "ÜCRETSİZ" else formatCash(sw.price), style = MaterialTheme.typography.labelSmall, color = CashGold)
                }
            }
        }
    }
}

@Composable
private fun PerformanceTabPanel(hp: Int, tuning: CarTuning, viewModel: GameViewModel) {
    Surface(color = AsphaltCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, TurboCyan.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed, null, tint = TurboCyan)
            Text("$hp HP", style = MaterialTheme.typography.titleLarge, color = TurboCyan)
        }
    }
    listOf(
        Triple("engine", "Motor (HP)", tuning.engineLevel),
        Triple("turbo", "Turbo Boost", tuning.turboLevel),
        Triple("brake", "Fren Gücü", tuning.brakeLevel),
        Triple("handling", "Yol Tutuş", tuning.handlingLevel),
        Triple("nos", "NOS Tüpü", tuning.nosLevel)
    ).forEach { (key, title, lvl) ->
        Surface(color = AsphaltCard, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AsphaltBorder), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$title  SV $lvl/5", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    LinearProgressIndicator(progress = { lvl / 5f }, color = NitroOrange, trackColor = AsphaltSurfaceHigh, modifier = Modifier.fillMaxWidth().height(6.dp))
                }
                Button(
                    onClick = { viewModel.upgradeStat(key) },
                    enabled = lvl < 5,
                    colors = ButtonDefaults.buttonColors(containerColor = CashGold, contentColor = CarbonBlack),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (lvl >= 5) "MAX" else formatCash(2000 * lvl), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
