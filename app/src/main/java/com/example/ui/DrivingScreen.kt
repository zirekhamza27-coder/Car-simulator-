package com.example.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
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
import com.example.data.CameraViewMode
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
import com.example.game.Renderer3D.render3DWorld
import com.example.game.VfxEngine
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.example.game.WorldRenderer.drawFullMap
import com.example.game.WorldRenderer.drawMinimap
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.NitroOrange
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan
import kotlin.math.PI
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
        PlayerCarState(x = level.spawnX, y = level.spawnY, angle = level.spawnAngle)
    }
    val vfx = remember(level.id, level.mode) { VfxEngine() }

    val gasDown = remember { mutableStateOf(false) }
    val brakeDown = remember { mutableStateOf(false) }
    val handbrakeDown = remember { mutableStateOf(false) }
    val nosDown = remember { mutableStateOf(false) }
    val revBlastDown = remember { mutableStateOf(false) }
    val btnLeftDown = remember { mutableStateOf(false) }
    val btnRightDown = remember { mutableStateOf(false) }
    val wheelSteer = remember { mutableFloatStateOf(0f) }

    var gear by remember(level.id) { mutableStateOf(Gear.DRIVE) }
    var cameraMode by remember { mutableStateOf(CameraViewMode.CHASE_3D) }
    var headlightsOn by remember { mutableStateOf(true) }
    var hazardLights by remember { mutableStateOf(false) }
    var hornActive by remember { mutableStateOf(false) }

    var isPaused by remember { mutableStateOf(false) }
    var showFullMap by remember { mutableStateOf(false) }
    var cameraToast by remember { mutableStateOf<String?>(null) }
    var cameraToastTrigger by remember { mutableIntStateOf(0) }
    var levelCompleted by remember { mutableStateOf(false) }
    var driftFinished by remember { mutableStateOf(false) }
    var earnedStars by remember { mutableIntStateOf(0) }
    var sessionRewardCash by remember { mutableIntStateOf(0) }

    var telemetry by remember { mutableStateOf(HudTelemetry()) }
    var frameTick by remember { mutableIntStateOf(0) }
    var pulseTime by remember { mutableFloatStateOf(0f) }
    var smoothedCamYaw by remember(level.id, level.mode) { mutableFloatStateOf(level.spawnAngle) }
    var parkingAligned by remember { mutableStateOf(false) }

    LaunchedEffect(cameraToastTrigger) {
        if (cameraToastTrigger > 0) {
            kotlinx.coroutines.delay(1400)
            cameraToast = null
        }
    }

    if (showFullMap) {
        BackHandler { showFullMap = false }
    }

    DisposableEffect(Unit) {
        audioEngine.engineActive = true
        onDispose {
            audioEngine.engineActive = false
            audioEngine.hornActive = false
            audioEngine.slipAmount = 0f
            audioEngine.nosActive = false
        }
    }

    LaunchedEffect(level.id, level.mode, isPaused, showFullMap, levelCompleted, driftFinished) {
        if (isPaused || showFullMap || levelCompleted || driftFinished) {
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

                val events = PhysicsEngine.stepCar(carState, input, carSpec, tuning, level, uiState.weatherMode, vfx, dt)
                PhysicsEngine.updateTraffic(level.trafficCars, carState, dt)
                PhysicsEngine.updateNpcs(level.npcs, carState, dt, honking = hornActive)
                vfx.update(dt, uiState.weatherMode == WeatherMode.RAIN)

                // Smooth trailing 3D chase camera yaw
                var yawDiff = carState.angle - smoothedCamYaw
                while (yawDiff > PI) yawDiff -= (2 * PI).toFloat()
                while (yawDiff < -PI) yawDiff += (2 * PI).toFloat()
                smoothedCamYaw += yawDiff * (dt * (if (cameraMode == CameraViewMode.HOOD_3D || cameraMode == CameraViewMode.COCKPIT_3D) 14f else 5.8f)).coerceAtMost(1f)

                audioEngine.rpm = carState.rpm
                audioEngine.throttle = input.throttle
                audioEngine.boostPsi = carState.boostPsi
                audioEngine.slipAmount = carState.slipAmount
                audioEngine.nosActive = input.nos && carState.nosAmount > 0.02f && input.throttle > 0.1f
                audioEngine.hornActive = hornActive
                audioEngine.backfirePower = 0.45f + tuning.backfireLevel * 0.15f

                if (events.backfireTriggered) {
                    backfires++
                    audioEngine.triggerBackfire(if (events.bigBackfire) 1.05f else 0.65f)
                    if (events.bigBackfire) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
                if (events.blowOffTriggered) audioEngine.triggerBlowOff()
                if (events.collisionStrength > 0.25f) {
                    collisions++
                    audioEngine.triggerImpact(events.collisionStrength)
                    vfx.emitCollisionSparks(events.hitX, events.hitY, events.collisionStrength)
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    if (driftCurrent > 0) {
                        driftCurrent = 0
                        driftCombo = 1
                        vfx.addPopup(carState.x, carState.y, "DRİFT İPTAL", 0xFFFF2E4C)
                    }
                }
                if (events.speedTrapPassed > 0) {
                    val reward = events.speedTrapPassed * 4
                    viewModel.awardSessionCash(reward)
                    vfx.addPopup(carState.x, carState.y, "RADAR ${events.speedTrapPassed} KM/H +₺$reward", 0xFF00D4FF)
                }

                val driftingNow = carState.slipAmount > 0.28f && carState.speedKmh >= 24
                if (driftingNow) {
                    val inBonusZone = level.driftZones.any { hypot(carState.x - it.x, carState.y - it.y) < it.radius }
                    driftCurrent += ((carState.slipAmount * carState.speedKmh * dt * 2.4f) * driftCombo * (if (inBonusZone) 2 else 1)).toInt()
                    driftDropTimer = 1.45f
                    if (driftCurrent > 400 && driftCombo < 2) driftCombo = 2
                    if (driftCurrent > 1200 && driftCombo < 3) driftCombo = 3
                    if (driftCurrent > 2600 && driftCombo < 5) driftCombo = 5
                } else if (driftCurrent > 0) {
                    driftDropTimer -= dt
                    if (driftDropTimer <= 0f) {
                        driftBanked += driftCurrent
                        val driftCash = (driftCurrent / 8).coerceAtLeast(10)
                        if (level.mode != GameMode.PARKING) {
                            viewModel.awardSessionCash(driftCash)
                            vfx.addPopup(carState.x, carState.y, "+₺$driftCash DRİFT", 0xFF00E676)
                        }
                        driftCurrent = 0
                        driftCombo = 1
                    }
                }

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

                var distToSpot = 999f
                var angErr = 90f
                var inside = false
                level.parkingSpot?.let { spot ->
                    distToSpot = hypot(carState.x - spot.x, carState.y - spot.y)
                    angErr = PhysicsEngine.parkingAngleErrorDeg(carState.angle, spot.angle)
                    inside = distToSpot < 28f && angErr < 20f
                    parkingAligned = inside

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
                        backfireCount = backfires,
                        collisionCount = collisions,
                        parkingDistance = distToSpot,
                        parkingAngleDiffDeg = angErr,
                        isInsideParkingBay = inside,
                        parkingHoldProgress = (parkingHold / 1.1f).coerceIn(0f, 1f),
                        elapsedTime = elapsed
                    )
                }

                frameTick++
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(CarbonBlack)) {
        // FULL-SCREEN 3D PERSPECTIVE WORLD CANVAS
        Canvas(modifier = Modifier.fillMaxSize().testTag("game_canvas")) {
            val _tick = frameTick
            render3DWorld(
                level = level,
                car = carState,
                spec = carSpec,
                tuning = tuning,
                vfx = vfx,
                cameraMode = cameraMode,
                timeOfDay = uiState.timeOfDay,
                weather = uiState.weatherMode,
                headlightsOn = headlightsOn,
                leftBlinker = false,
                rightBlinker = false,
                hazardLights = hazardLights,
                parkingAligned = parkingAligned,
                parkingHoldProgress = telemetry.parkingHoldProgress,
                pulseTime = pulseTime,
                smoothedCamYaw = smoothedCamYaw,
                hornActive = hornActive
            )
        }

        // LANDSCAPE HUD OVERLAY
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP BAR
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuickHudIconChip(Icons.Default.Pause, "Duraklat", false, NitroOrange, { isPaused = true }, "btn_pause")
                    Surface(color = Color(0xCC0C1118), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AsphaltBorder)) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(
                                text = when (level.mode) {
                                    GameMode.PARKING -> "BÖLÜM ${level.id}"
                                    GameMode.DRIFT_ARENA -> "${telemetry.driftTimeLeft.toInt()} SN"
                                    GameMode.FREE_ROAM -> "YAVUZELİ"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = NitroOrange
                            )
                            Text(formatCash(uiState.profile.cash), style = MaterialTheme.typography.labelSmall, color = CashGold)
                        }
                    }

                    // Prominent Camera Switcher Pill showing active mode label
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val entries = CameraViewMode.entries
                                cameraMode = entries[(cameraMode.ordinal + 1) % entries.size]
                                cameraToast = "KAMERA: ${cameraMode.label.uppercase()}"
                                cameraToastTrigger++
                            }
                            .testTag("btn_camera_mode"),
                        color = TurboCyan.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.3.dp, TurboCyan.copy(alpha = 0.78f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Kamera Değiştir", tint = TurboCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = cameraMode.shortTag,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }

                    // Compact quick utility strip right alongside camera badge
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
                    QuickHudIconChip(Icons.Default.CloudQueue, "Yağmur", uiState.weatherMode == WeatherMode.RAIN, TurboCyan, { viewModel.toggleWeather() }, "btn_weather")
                    QuickHudIconChip(Icons.Default.LightMode, "Far", headlightsOn, Color(0xFFFFF59D), { headlightsOn = !headlightsOn }, "btn_headlights")
                    QuickHudIconChip(Icons.Default.Warning, "Dörtlü", hazardLights, NitroOrange, { hazardLights = !hazardLights }, "btn_hazards")
                    QuickHudIconChip(Icons.Default.TouchApp, "Kontrol", uiState.steeringMode == SteeringMode.WHEEL, TurboCyan, { viewModel.toggleSteeringMode() }, "btn_steer_mode")
                    QuickHudIconChip(
                        if (uiState.profile.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        "Ses",
                        uiState.profile.soundEnabled,
                        ParkEmerald,
                        { viewModel.toggleSound() },
                        "btn_sound"
                    )
                }

                // Right: Interactive Minimap + Parking/Drift Pill
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    if (level.mode == GameMode.PARKING) {
                        Surface(
                            color = Color(0xCC0C1118),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, if (telemetry.isInsideParkingBay) ParkEmerald else Color(0xFFFFC400).copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (telemetry.isInsideParkingBay) "DUR / P!" else "${telemetry.parkingDistance.toInt()}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (telemetry.isInsideParkingBay) ParkEmerald else Color(0xFFFFC400)
                                )
                                Text("Açı: ${telemetry.parkingAngleDiffDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    } else if (telemetry.driftScore > 0 || level.mode == GameMode.DRIFT_ARENA) {
                        Surface(color = Color(0xCC0C1118), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.5.dp, NitroOrange)) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("DRİFT ${telemetry.driftScore} x${telemetry.driftCombo}", style = MaterialTheme.typography.labelMedium, color = NitroOrange)
                                Text("TOPLAM: ${telemetry.driftBanked}", style = MaterialTheme.typography.labelSmall, color = ParkEmerald)
                            }
                        }
                    }

                    // Tappable Minimap opens full interactive Yavuzeli Haritası
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullMap = true }
                            .testTag("btn_open_map")
                    ) {
                        Canvas(modifier = Modifier.size(86.dp)) {
                            val _tick = frameTick
                            drawMinimap(level, carState)
                        }
                        Surface(
                            color = Color(0xD80E141E),
                            shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                            border = BorderStroke(1.dp, TurboCyan.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Default.Map, null, tint = TurboCyan, modifier = Modifier.size(11.dp))
                                Text(
                                    text = if (level.mode == GameMode.FREE_ROAM) "YAVUZELİ" else "HARİTA",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Camera Switch Toast Banner
            cameraToast?.let { msg ->
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
                    color = Color(0xE60C121C),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, TurboCyan)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Videocam, null, tint = TurboCyan, modifier = Modifier.size(16.dp))
                        Text(msg, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }

            // BOTTOM LANDSCAPE CONTROLS
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (uiState.steeringMode == SteeringMode.WHEEL) {
                    SteeringWheelControl(onSteerChange = { wheelSteer.floatValue = it }, sizeDp = 128.dp)
                } else {
                    ButtonSteeringControls(
                        onLeftChange = { btnLeftDown.value = it },
                        onRightChange = { btnRightDown.value = it }
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Prominent thumb-accessible Horn (KORNA) button right next to tachometer
                    HoldControlButton(
                        onPressedChange = { pressed ->
                            hornActive = pressed
                            if (pressed) {
                                audioEngine.triggerHornBurst(0.28f)
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        },
                        modifier = Modifier.size(58.dp).testTag("btn_horn"),
                        color = Color(0xDD2E2307),
                        activeColor = CashGold,
                        borderColor = CashGold,
                        shape = RoundedCornerShape(50)
                    ) { isDown ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = "Korna",
                                tint = if (isDown) CarbonBlack else CashGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.hud_horn),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                color = if (isDown) CarbonBlack else TextPrimary
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GearSelectorBar(currentGear = gear, onSelectGear = { gear = it })
                        CompactTachometerHud(telemetry = telemetry)
                    }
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

        if (showFullMap) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD805070B))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = AsphaltCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, TurboCyan.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Map, null, tint = TurboCyan, modifier = Modifier.size(22.dp))
                                Text(
                                    text = if (level.mode == GameMode.FREE_ROAM) "YAVUZELİ HARİTASI • GAZİANTEP" else level.title.uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                            }
                            Surface(
                                color = Color(0xFF232C3C),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showFullMap = false }
                                    .testTag("btn_close_map")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, "Kapat", tint = TextPrimary)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.weight(1.65f).fillMaxHeight()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val _tick = frameTick
                                    drawFullMap(level, carState)
                                }
                            }

                            if (level.landmarks.isNotEmpty()) {
                                Column(
                                    modifier = Modifier.weight(0.95f).fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "HIZLI GİT (IŞINLAN)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CashGold
                                    )
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(level.landmarks) { lm ->
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        carState.x = lm.spawnX
                                                        carState.y = lm.spawnY
                                                        carState.angle = lm.spawnAngle
                                                        carState.vx = 0f
                                                        carState.vy = 0f
                                                        carState.angularVel = 0f
                                                        smoothedCamYaw = lm.spawnAngle
                                                        vfx.addPopup(lm.spawnX, lm.spawnY, lm.name, lm.colorHex)
                                                        showFullMap = false
                                                    },
                                                color = Color(0xFF192231),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, Color(lm.colorHex).copy(alpha = 0.55f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(Icons.Default.LocationOn, null, tint = Color(lm.colorHex), modifier = Modifier.size(18.dp))
                                                    Text(lm.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isPaused) {
            OverlayDialogCard(title = stringResource(R.string.hud_pause), subtitle = "${carSpec.name} • ${level.title}") {
                Button(onClick = { isPaused = false }, colors = ButtonDefaults.buttonColors(containerColor = ParkEmerald, contentColor = CarbonBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.hud_resume), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { isPaused = false; viewModel.restartActiveLevel() }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.hud_restart))
                }
                OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.hud_exit_menu))
                }
            }
        }

        if (levelCompleted) {
            OverlayDialogCard(title = stringResource(R.string.win_title), subtitle = "Süre: ${"%.1f".format(telemetry.elapsedTime)} sn • Çarpışma: ${telemetry.collisionCount}") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        Icon(Icons.Default.Star, null, tint = if (idx < earnedStars) CashGold else TextMuted, modifier = Modifier.size(34.dp))
                    }
                }
                Text("+${formatCash(sessionRewardCash)}", style = MaterialTheme.typography.headlineMedium, color = CashGold)
                if (level.id < 10) {
                    Button(onClick = { onNextLevel(level.id + 1) }, colors = ButtonDefaults.buttonColors(containerColor = ParkEmerald, contentColor = CarbonBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(stringResource(R.string.hud_next_level), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(onClick = { viewModel.restartActiveLevel() }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.hud_restart))
                }
                OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.hud_exit_menu))
                }
            }
        }

        if (driftFinished) {
            OverlayDialogCard(title = stringResource(R.string.drift_done_title), subtitle = "Toplam Skor: ${telemetry.driftBanked + telemetry.driftScore}") {
                Text("+${formatCash(sessionRewardCash)}", style = MaterialTheme.typography.headlineMedium, color = CashGold)
                Button(onClick = { viewModel.restartActiveLevel() }, colors = ButtonDefaults.buttonColors(containerColor = NitroOrange, contentColor = CarbonBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.hud_restart), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth().height(48.dp)) {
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
    Box(modifier = Modifier.fillMaxSize().background(Color(0xAA05070B)), contentAlignment = Alignment.Center) {
        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, NitroOrange.copy(alpha = 0.7f)),
            modifier = Modifier.padding(20.dp).width(380.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(2.dp))
                content()
            }
        }
    }
}
