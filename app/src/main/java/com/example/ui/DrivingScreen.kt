package com.example.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameMode
import com.example.data.Gear
import com.example.data.HudTelemetry
import com.example.data.SteeringMode
import com.example.data.TimeOfDay
import com.example.data.WeatherMode
import com.example.data.formatCash
import com.example.game.ControlInput
import com.example.game.GameAudioEngine
import com.example.game.LevelDef
import com.example.game.PhysicsEngine
import com.example.game.PlayerCarState
import com.example.game.VfxEngine
import com.example.game.WorldRenderer.drawMinimap
import com.example.game.WorldRenderer.renderWorld
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.RedlineCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlin.math.hypot

@Composable
fun DrivingScreen(
    uiState: MainUiState,
    level: LevelDef,
    viewModel: GameViewModel,
    audioEngine: GameAudioEngine,
    onExit: () -> Unit,
    onNextLevel: (Int) -> Unit
) {
    val view = LocalView.current
    val carSpec = uiState.selectedCarSpec
    val tuning = uiState.selectedCarTuning

    val carState = remember(level.id, level.mode) {
        PlayerCarState(
            x = level.spawnX,
            y = level.spawnY,
            angle = level.spawnAngle
        )
    }
    val vfx = remember(level.id, level.mode) { VfxEngine() }

    // Input mutable states (read inside 60fps loop without triggering Compose tree rebuilds)
    val gasDown = remember { mutableStateOf(false) }
    val brakeDown = remember { mutableStateOf(false) }
    val handbrakeDown = remember { mutableStateOf(false) }
    val nosDown = remember { mutableStateOf(false) }
    val revBlastDown = remember { mutableStateOf(false) }
    val btnLeftDown = remember { mutableStateOf(false) }
    val btnRightDown = remember { mutableStateOf(false) }
    val wheelSteer = remember { mutableFloatStateOf(0f) }

    var gear by remember(level.id) { mutableStateOf(Gear.DRIVE) }
    var headlightsOn by remember { mutableStateOf(true) }
    var leftBlinker by remember { mutableStateOf(false) }
    var rightBlinker by remember { mutableStateOf(false) }
    var hazardLights by remember { mutableStateOf(false) }
    var hornActive by remember { mutableStateOf(false) }

    var isPaused by remember { mutableStateOf(false) }
    var levelCompleted by remember { mutableStateOf(false) }
    var driftFinished by remember { mutableStateOf(false) }
    var earnedStars by remember { mutableIntStateOf(0) }
    var sessionRewardCash by remember { mutableIntStateOf(0) }

    var telemetry by remember { mutableStateOf(HudTelemetry()) }
    var frameTick by remember { mutableIntStateOf(0) }
    var pulseTime by remember { mutableFloatStateOf(0f) }
    var cameraX by remember { mutableFloatStateOf(level.spawnX) }
    var cameraY by remember { mutableFloatStateOf(level.spawnY) }
    var cameraZoom by remember { mutableFloatStateOf(1.1f) }
    var parkingAligned by remember { mutableStateOf(false) }

    // Manage engine audio lifecycle
    DisposableEffect(Unit) {
        audioEngine.engineActive = true
        onDispose {
            audioEngine.engineActive = false
            audioEngine.hornActive = false
            audioEngine.slipAmount = 0f
            audioEngine.nosActive = false
        }
    }

    LaunchedEffect(level.id, level.mode, isPaused, levelCompleted, driftFinished) {
        if (isPaused || levelCompleted || driftFinished) {
            audioEngine.engineActive = false
            audioEngine.slipAmount = 0f
            return@LaunchedEffect
        }
        audioEngine.engineActive = true

        var lastNanos = 0L
        var uiSyncTimer = 0f
        var sensorBeepTimer = 0f
        var parkingHold = 0f
        var elapsed = telemetry.elapsedTime
        var driftTimeLeft = if (level.mode == GameMode.DRIFT_ARENA) telemetry.driftTimeLeft else 90f
        var driftCurrent = telemetry.driftScore
        var driftBanked = telemetry.driftBanked
        var driftCombo = telemetry.driftCombo
        var driftDropTimer = 0f
        var collisions = telemetry.collisionCount
        var backfires = telemetry.backfireCount
        var cashEarned = telemetry.cashEarnedInSession

        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                pulseTime += dt
                elapsed += dt

                val steer = if (uiState.steeringMode == SteeringMode.WHEEL) {
                    wheelSteer.floatValue
                } else {
                    (if (btnRightDown.value) 1f else 0f) - (if (btnLeftDown.value) 1f else 0f)
                }

                val input = ControlInput(
                    throttle = if (gasDown.value) 1f else 0f,
                    brake = if (brakeDown.value) 1f else 0f,
                    steer = steer,
                    handbrake = handbrakeDown.value,
                    nos = nosDown.value,
                    revBlast = revBlastDown.value,
                    gear = gear
                )

                val events = PhysicsEngine.stepCar(
                    car = carState,
                    input = input,
                    spec = carSpec,
                    tuning = tuning,
                    level = level,
                    weather = uiState.weatherMode,
                    vfx = vfx,
                    dt = dt
                )
                PhysicsEngine.updateTraffic(level.trafficCars, carState, dt)
                vfx.update(dt, uiState.weatherMode == WeatherMode.RAIN)

                // Audio sync
                audioEngine.rpm = carState.rpm
                audioEngine.throttle = input.throttle
                audioEngine.boostPsi = carState.boostPsi
                audioEngine.slipAmount = carState.slipAmount
                audioEngine.nosActive = input.nos && carState.nosAmount > 0.02f && input.throttle > 0.1f
                audioEngine.hornActive = hornActive
                audioEngine.backfirePower = 0.55f + tuning.backfireLevel * 0.18f

                if (events.backfireTriggered) {
                    backfires++
                    audioEngine.triggerBackfire(if (events.bigBackfire) 1.25f else 0.78f)
                    if (events.bigBackfire) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        if (level.mode == GameMode.FREE_ROAM && backfires % 5 == 0) {
                            cashEarned += 50
                            viewModel.awardSessionCash(50)
                            vfx.addPopup(carState.x, carState.y - 40f, "+₺50 ALEV!", 0xFFFF9248)
                        }
                    }
                }
                if (events.blowOffTriggered) {
                    audioEngine.triggerBlowOff()
                }
                if (events.collisionStrength > 0.25f) {
                    collisions++
                    audioEngine.triggerImpact(events.collisionStrength)
                    vfx.emitCollisionSparks(events.hitX, events.hitY, events.collisionStrength)
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    if (driftCurrent > 0) {
                        driftCurrent = 0
                        driftCombo = 1
                        vfx.addPopup(carState.x, carState.y - 45f, "DRİFT İPTAL", 0xFFFF2E4C)
                    }
                }
                if (events.speedTrapPassed > 0) {
                    val reward = events.speedTrapPassed * 4
                    cashEarned += reward
                    viewModel.awardSessionCash(reward)
                    vfx.addPopup(carState.x, carState.y - 52f, "RADAR ${events.speedTrapPassed} KM/H +₺$reward", 0xFF00D4FF)
                }

                // Drift scoring logic (Free Roam & Drift Arena!)
                val driftingNow = carState.slipAmount > 0.28f && carState.speedKmh >= 24
                if (driftingNow) {
                    val inBonusZone = level.driftZones.any { hypot(carState.x - it.x, carState.y - it.y) < it.radius }
                    val zoneMult = if (inBonusZone) 2 else 1
                    driftCurrent += ((carState.slipAmount * carState.speedKmh * dt * 2.4f) * driftCombo * zoneMult).toInt()
                    driftDropTimer = 1.45f
                    if (driftCurrent > 400 && driftCombo < 2) driftCombo = 2
                    if (driftCurrent > 1200 && driftCombo < 3) driftCombo = 3
                    if (driftCurrent > 2600 && driftCombo < 5) driftCombo = 5
                } else if (driftCurrent > 0) {
                    driftDropTimer -= dt
                    if (driftDropTimer <= 0f) {
                        val banked = driftCurrent
                        driftBanked += banked
                        val driftCash = (banked / 8).coerceAtLeast(10)
                        if (level.mode != GameMode.PARKING) {
                            cashEarned += driftCash
                            viewModel.awardSessionCash(driftCash)
                            vfx.addPopup(carState.x, carState.y - 46f, "+₺$driftCash DRİFT!", 0xFF00E676)
                        }
                        driftCurrent = 0
                        driftCombo = 1
                    }
                }

                // Drift Arena Timer
                if (level.mode == GameMode.DRIFT_ARENA) {
                    driftTimeLeft = (driftTimeLeft - dt).coerceAtLeast(0f)
                    if (driftTimeLeft <= 0f) {
                        val total = driftBanked + driftCurrent
                        val bonus = (total / 4).coerceAtLeast(500)
                        sessionRewardCash = bonus
                        viewModel.recordDriftComplete(total, bonus)
                        audioEngine.triggerWinChime()
                        driftFinished = true
                    }
                }

                // Parking Mode completion check
                var distToSpot = 999f
                var angErr = 90f
                var inside = false
                level.parkingSpot?.let { spot ->
                    distToSpot = hypot(carState.x - spot.x, carState.y - spot.y)
                    angErr = PhysicsEngine.parkingAngleErrorDeg(carState.angle, spot.angle)
                    inside = distToSpot < 26f && angErr < 18f
                    parkingAligned = inside

                    // Parking distance sensor beeps
                    if (distToSpot < 220f && carState.speedKmh > 2 && !inside) {
                        sensorBeepTimer -= dt
                        if (sensorBeepTimer <= 0f) {
                            audioEngine.triggerSensorBeep(distToSpot < 90f)
                            sensorBeepTimer = (distToSpot / 300f).coerceIn(0.16f, 0.7f)
                        }
                    }

                    if (inside && carState.speedKmh < 8) {
                        parkingHold += dt * (if (gear == Gear.PARK) 1.8f else 1.0f)
                        if (parkingHold >= 1.1f && !levelCompleted) {
                            val stars = when {
                                collisions == 0 && elapsed < 35f -> 3
                                collisions <= 2 -> 2
                                else -> 1
                            }
                            val reward = level.rewardCash + (stars * 450)
                            earnedStars = stars
                            sessionRewardCash = reward
                            viewModel.recordParkingComplete(level.id, stars, elapsed, reward)
                            audioEngine.triggerWinChime()
                            levelCompleted = true
                        }
                    } else {
                        parkingHold = (parkingHold - dt * 1.5f).coerceAtLeast(0f)
                    }
                }

                // Smooth velocity-lead camera & dynamic speed zoom
                val lookAheadX = carState.x + carState.vx * 0.22f
                val lookAheadY = carState.y + carState.vy * 0.22f
                cameraX += (lookAheadX - cameraX) * (dt * 6.5f).coerceAtMost(1f)
                cameraY += (lookAheadY - cameraY) * (dt * 6.5f).coerceAtMost(1f)
                val targetZoom = (1.26f - (carState.speedKmh / 420f)).coerceIn(0.76f, 1.26f)
                cameraZoom += (targetZoom - cameraZoom) * (dt * 3.5f).coerceAtMost(1f)

                uiSyncTimer += dt
                if (uiSyncTimer >= 0.06f) {
                    uiSyncTimer = 0f
                    telemetry = HudTelemetry(
                        speedKmh = carState.speedKmh,
                        rpm = carState.rpm,
                        gear = gear,
                        forwardGearNum = carState.forwardGearNum,
                        boostPsi = carState.boostPsi,
                        nosAmount = carState.nosAmount,
                        fuelAmount = carState.fuelAmount,
                        isDrifting = driftingNow,
                        driftScore = driftCurrent,
                        driftBanked = driftBanked,
                        driftCombo = driftCombo,
                        driftTimeLeft = driftTimeLeft,
                        cashEarnedInSession = cashEarned,
                        backfireCount = backfires,
                        collisionCount = collisions,
                        health = carState.health,
                        parkingDistance = distToSpot,
                        parkingAngleDiffDeg = angErr,
                        isInsideParkingBay = inside,
                        parkingHoldProgress = (parkingHold / 1.1f).coerceIn(0f, 1f),
                        elapsedTime = elapsed,
                        headlightsOn = headlightsOn,
                        leftBlinker = leftBlinker,
                        rightBlinker = rightBlinker,
                        hazardLights = hazardLights
                    )
                }

                frameTick++
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(CarbonBlack)) {
        // FULL-BLEED 60FPS GAME WORLD CANVAS
        Canvas(modifier = Modifier.fillMaxSize().testTag("game_canvas")) {
            val _tick = frameTick
            renderWorld(
                level = level,
                car = carState,
                spec = carSpec,
                tuning = tuning,
                vfx = vfx,
                timeOfDay = uiState.timeOfDay,
                weather = uiState.weatherMode,
                headlightsOn = headlightsOn,
                leftBlinker = leftBlinker,
                rightBlinker = rightBlinker,
                hazardLights = hazardLights,
                parkingAligned = parkingAligned,
                parkingHoldProgress = telemetry.parkingHoldProgress,
                pulseTime = pulseTime,
                cameraX = cameraX,
                cameraY = cameraY,
                cameraZoom = cameraZoom
            )
        }

        // SAFE-AREA ADAPTIVE HUD OVERLAY
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val isLandscape = maxWidth > maxHeight

            // TOP HUD ROW
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left: Pause + Mode/Level status badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickHudIconChip(
                        icon = Icons.Default.Pause,
                        contentDescription = "Duraklat",
                        active = false,
                        activeColor = NitroOrange,
                        onClick = { isPaused = true },
                        testTag = "btn_pause"
                    )
                    Surface(
                        color = Color(0xCC0C1118),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AsphaltBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = when (level.mode) {
                                    GameMode.PARKING -> "BÖLÜM ${level.id}"
                                    GameMode.DRIFT_ARENA -> "${telemetry.driftTimeLeft.toInt()} SN"
                                    GameMode.FREE_ROAM -> "SERBEST"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = NitroOrange
                            )
                            Text(
                                text = formatCash(uiState.profile.cash),
                                style = MaterialTheme.typography.labelSmall,
                                color = CashGold
                            )
                        }
                    }
                }

                // Center: Parking Alignment Sensor OR Drift Combo Score
                if (level.mode == GameMode.PARKING) {
                    Surface(
                        color = Color(0xCC0C1118),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (telemetry.isInsideParkingBay) ParkEmerald else Color(0xFFFFC400).copy(alpha = 0.6f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (telemetry.isInsideParkingBay) "DUR / P'YE AL!" else "${telemetry.parkingDistance.toInt()}m",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (telemetry.isInsideParkingBay) ParkEmerald else Color(0xFFFFC400)
                            )
                            Text(
                                text = "Açı: ${telemetry.parkingAngleDiffDeg.toInt()}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else if (telemetry.driftScore > 0 || level.mode == GameMode.DRIFT_ARENA) {
                    Surface(
                        color = Color(0xCC0C1118),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, NitroOrange)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "DRİFT ${telemetry.driftScore} x${telemetry.driftCombo}",
                                style = MaterialTheme.typography.labelLarge,
                                color = NitroOrange
                            )
                            Text(
                                text = "TOPLAM: ${telemetry.driftBanked}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParkEmerald
                            )
                        }
                    }
                }

                // Right: Minimap + compact car toggle strip
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Canvas(
                        modifier = Modifier.size(if (isLandscape) 94.dp else 74.dp)
                    ) {
                        val _tick = frameTick
                        drawMinimap(level, carState)
                    }
                }
            }

            // COMPACT UTILITY STRIP (Time-of-day, Rain, Lights, Hazards, Horn, Steering, Sound)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickHudIconChip(
                    icon = when (uiState.timeOfDay) {
                        TimeOfDay.DAY -> Icons.Default.WbSunny
                        TimeOfDay.SUNSET -> Icons.Default.WbTwilight
                        TimeOfDay.NIGHT -> Icons.Default.Nightlight
                    },
                    contentDescription = "Zaman",
                    active = true,
                    activeColor = CashGold,
                    onClick = { viewModel.cycleTimeOfDay() },
                    testTag = "btn_time_of_day"
                )
                QuickHudIconChip(
                    icon = Icons.Default.CloudQueue,
                    contentDescription = "Yağmur",
                    active = uiState.weatherMode == WeatherMode.RAIN,
                    activeColor = TurboCyan,
                    onClick = { viewModel.toggleWeather() },
                    testTag = "btn_weather"
                )
                QuickHudIconChip(
                    icon = Icons.Default.LightMode,
                    contentDescription = "Far",
                    active = headlightsOn,
                    activeColor = Color(0xFFFFF59D),
                    onClick = { headlightsOn = !headlightsOn },
                    testTag = "btn_headlights"
                )
                QuickHudIconChip(
                    icon = Icons.Default.Warning,
                    contentDescription = "Dörtlü",
                    active = hazardLights,
                    activeColor = NitroOrange,
                    onClick = { hazardLights = !hazardLights },
                    testTag = "btn_hazards"
                )
                QuickHudIconChip(
                    icon = Icons.Default.TouchApp,
                    contentDescription = "Kontrol",
                    active = uiState.steeringMode == SteeringMode.WHEEL,
                    activeColor = TurboCyan,
                    onClick = { viewModel.toggleSteeringMode() },
                    testTag = "btn_steer_mode"
                )
                QuickHudIconChip(
                    icon = if (uiState.profile.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = "Ses",
                    active = uiState.profile.soundEnabled,
                    activeColor = ParkEmerald,
                    onClick = { viewModel.toggleSound() },
                    testTag = "btn_sound"
                )
                HoldControlButton(
                    onPressedChange = { hornActive = it },
                    modifier = Modifier.size(48.dp).testTag("btn_horn"),
                    shape = RoundedCornerShape(50),
                    activeColor = CashGold
                ) {
                    Icon(Icons.Default.NotificationsActive, "Korna", tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
            }

            // BOTTOM CONTROLS CLUSTER (Adaptive for Portrait & Landscape!)
            if (isLandscape) {
                // Landscape: Steering Left, Tacho Center, Gear + Pedals Right
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (uiState.steeringMode == SteeringMode.WHEEL) {
                        SteeringWheelControl(
                            onSteerChange = { wheelSteer.floatValue = it },
                            sizeDp = 126.dp
                        )
                    } else {
                        ButtonSteeringControls(
                            onLeftChange = { btnLeftDown.value = it },
                            onRightChange = { btnRightDown.value = it }
                        )
                    }

                    CompactTachometerHud(telemetry = telemetry)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        GearSelectorBar(currentGear = gear, onSelectGear = { gear = it })
                        PedalControlsCluster(
                            onGasChange = { gasDown.value = it },
                            onBrakeChange = { brakeDown.value = it },
                            onHandbrakeChange = { handbrakeDown.value = it },
                            onNosChange = { nosDown.value = it },
                            onRevBlastChange = { revBlastDown.value = it }
                        )
                    }
                }
            } else {
                // Portrait: Tacho & Gear neatly above Ergonomic Bottom Controls
                Column(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        CompactTachometerHud(telemetry = telemetry)
                        GearSelectorBar(currentGear = gear, onSelectGear = { gear = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (uiState.steeringMode == SteeringMode.WHEEL) {
                            SteeringWheelControl(
                                onSteerChange = { wheelSteer.floatValue = it },
                                sizeDp = 122.dp
                            )
                        } else {
                            ButtonSteeringControls(
                                onLeftChange = { btnLeftDown.value = it },
                                onRightChange = { btnRightDown.value = it }
                            )
                        }
                        PedalControlsCluster(
                            onGasChange = { gasDown.value = it },
                            onBrakeChange = { brakeDown.value = it },
                            onHandbrakeChange = { handbrakeDown.value = it },
                            onNosChange = { nosDown.value = it },
                            onRevBlastChange = { revBlastDown.value = it }
                        )
                    }
                }
            }
        }

        // PAUSE OVERLAY
        if (isPaused) {
            OverlayDialogCard(
                title = stringResource(R.string.hud_pause),
                subtitle = "${carSpec.name} • ${level.title}"
            ) {
                Button(
                    onClick = { isPaused = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ParkEmerald, contentColor = CarbonBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_resume), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        isPaused = false
                        viewModel.restartActiveLevel()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hud_restart))
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_exit_menu))
                }
            }
        }

        // LEVEL COMPLETE OVERLAY
        if (levelCompleted) {
            OverlayDialogCard(
                title = stringResource(R.string.win_title),
                subtitle = "Süre: ${"%.1f".format(telemetry.elapsedTime)} sn • Çarpışma: ${telemetry.collisionCount}"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = if (idx < earnedStars) CashGold else TextMuted,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Text(
                    "+${formatCash(sessionRewardCash)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CashGold
                )
                if (level.id < 10) {
                    Button(
                        onClick = { onNextLevel(level.id + 1) },
                        colors = ButtonDefaults.buttonColors(containerColor = ParkEmerald, contentColor = CarbonBlack),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(stringResource(R.string.hud_next_level), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { viewModel.restartActiveLevel() },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_restart))
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_exit_menu))
                }
            }
        }

        // DRIFT SESSION FINISHED OVERLAY
        if (driftFinished) {
            OverlayDialogCard(
                title = stringResource(R.string.drift_done_title),
                subtitle = "Toplam Skor: ${telemetry.driftBanked + telemetry.driftScore} • Patlama: ${telemetry.backfireCount}"
            ) {
                Text(
                    "+${formatCash(sessionRewardCash)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CashGold
                )
                Button(
                    onClick = { viewModel.restartActiveLevel() },
                    colors = ButtonDefaults.buttonColors(containerColor = NitroOrange, contentColor = CarbonBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_restart), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.hud_exit_menu))
                }
            }
        }
    }
}

@Composable
private fun OverlayDialogCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA05070B)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, NitroOrange.copy(alpha = 0.7f)),
            modifier = Modifier.padding(24.dp).fillMaxWidth(0.85f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                content()
            }
        }
    }
}
