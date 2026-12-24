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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.WbIridescent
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CameraViewMode
import com.example.data.FreeRoamMapId
import com.example.data.GameMode
import com.example.data.Gear
import com.example.data.GraphicsQuality
import com.example.data.HudTelemetry
import com.example.data.SteeringMode
import com.example.data.TimeOfDay
import com.example.data.TransmissionMode
import com.example.data.WeatherMode
import com.example.data.formatCash
import com.example.game.ControlInput
import com.example.game.GameAudioEngine
import com.example.game.LevelDef
import com.example.game.PhysicsEngine
import com.example.game.PlayerCarState
import com.example.game.PlayerFootState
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
import kotlin.math.abs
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
    val footState = remember(level.id, level.mode) { PlayerFootState() }
    var isOnFoot by remember(level.id, level.mode) { mutableStateOf(false) }
    var carDistPx by remember(level.id, level.mode) { mutableFloatStateOf(0f) }

    val gasDown = remember { mutableStateOf(false) }
    val brakeDown = remember { mutableStateOf(false) }
    val handbrakeDown = remember { mutableStateOf(false) }
    val nosDown = remember { mutableStateOf(false) }
    val revBlastDown = remember { mutableStateOf(false) }
    val btnLeftDown = remember { mutableStateOf(false) }
    val btnRightDown = remember { mutableStateOf(false) }
    val wheelSteer = remember { mutableFloatStateOf(0f) }
    val footJoyX = remember { mutableFloatStateOf(0f) }
    val footJoyY = remember { mutableFloatStateOf(0f) }
    val runDown = remember { mutableStateOf(false) }

    // Hardware Keyboard & Mouse (USB/Bluetooth HID) state
    val focusRequester = remember { FocusRequester() }
    val kbUp = remember { mutableStateOf(false) }
    val kbDown = remember { mutableStateOf(false) }
    val kbLeft = remember { mutableStateOf(false) }
    val kbRight = remember { mutableStateOf(false) }
    val kbSpace = remember { mutableStateOf(false) }
    val kbShift = remember { mutableStateOf(false) }
    val kbRev = remember { mutableStateOf(false) }
    val kbHorn = remember { mutableStateOf(false) }
    val mouseRightBrake = remember { mutableStateOf(false) }
    val mouseSteerValue = remember { mutableFloatStateOf(0f) }
    var mouseSteerEnabled by remember { mutableStateOf(false) }
    var showKeyboardHelp by remember { mutableStateOf(false) }
    var hidActive by remember { mutableStateOf(false) }

    var gear by remember(level.id) { mutableStateOf(Gear.DRIVE) }
    var manualGearNum by remember(level.id) { mutableIntStateOf(1) }
    var cameraMode by remember { mutableStateOf(CameraViewMode.CHASE_3D) }
    var headlightsOn by remember { mutableStateOf(true) }
    var fogLightsOn by remember { mutableStateOf(true) }
    var highBeamDown = remember { mutableStateOf(false) }
    var leftBlinker by remember { mutableStateOf(false) }
    var rightBlinker by remember { mutableStateOf(false) }
    var hazardLights by remember { mutableStateOf(false) }
    var strobeOn by remember { mutableStateOf(false) }
    var sirenOn by remember { mutableStateOf(false) }
    var cruiseTargetPx by remember(level.id) { mutableFloatStateOf(0f) }
    var hornActive by remember { mutableStateOf(false) }
    var photoMode by remember { mutableStateOf(false) }
    var showCarPanel by remember { mutableStateOf(false) }

    // Free Roam Checkpoint Race Mission state
    var missionActive by remember(level.id) { mutableStateOf(false) }
    var missionWaypoints by remember(level.id) { mutableStateOf<List<Pair<String, Pair<Float, Float>>>>(emptyList()) }
    var missionIndex by remember(level.id) { mutableIntStateOf(0) }
    var missionTimeLeft by remember(level.id) { mutableFloatStateOf(0f) }
    var missionRewardCash by remember(level.id) { mutableIntStateOf(0) }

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
    var fpsDisplay by remember { mutableIntStateOf(60) }
    var pulseTime by remember { mutableFloatStateOf(0f) }
    var smoothedCamYaw by remember(level.id, level.mode) { mutableFloatStateOf(level.spawnAngle) }
    var parkingAligned by remember { mutableStateOf(false) }

    fun showToast(msg: String) {
        cameraToast = msg
        cameraToastTrigger++
    }

    fun clearAllHidInputs() {
        kbUp.value = false
        kbDown.value = false
        kbLeft.value = false
        kbRight.value = false
        kbSpace.value = false
        kbShift.value = false
        kbRev.value = false
        kbHorn.value = false
        highBeamDown.value = false
        mouseRightBrake.value = false
        mouseSteerValue.floatValue = 0f
    }

    fun cycleCamera(delta: Int = 1) {
        val entries = CameraViewMode.entries
        val next = (cameraMode.ordinal + delta + entries.size) % entries.size
        cameraMode = entries[next]
        showToast("KAMERA: ${cameraMode.label.uppercase()}")
    }

    fun toggleExitEnterCar() {
        if (isOnFoot) {
            val d = hypot(footState.x - carState.x, footState.y - carState.y)
            val distMeters = (d / 12f).toInt().coerceAtLeast(1)
            if (d < 130f) {
                footState.onFoot = false
                isOnFoot = false
                footJoyX.floatValue = 0f
                footJoyY.floatValue = 0f
                runDown.value = false
                smoothedCamYaw = carState.angle
                audioEngine.triggerDoorSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                showToast("ARABAYA BİNDİN")
            } else {
                showToast("ARABAYA YAKLAŞ (${distMeters}m)")
            }
        } else {
            if (carState.speedKmh <= 38) {
                carState.vx = 0f
                carState.vy = 0f
                carState.angularVel = 0f
                gasDown.value = false
                brakeDown.value = false
                handbrakeDown.value = false
                nosDown.value = false
                revBlastDown.value = false
                btnLeftDown.value = false
                btnRightDown.value = false
                wheelSteer.floatValue = 0f
                cruiseTargetPx = 0f
                PhysicsEngine.spawnPlayerAtDoor(footState, carState, carSpec)
                isOnFoot = true
                smoothedCamYaw = carState.angle + 0.55f
                audioEngine.triggerDoorSound()
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                showToast("ARABADAN İNDİN")
            } else {
                showToast("İNMEK İÇİN YAVAŞLA!")
            }
        }
    }

    LaunchedEffect(isPaused, showFullMap, showCarPanel, showKeyboardHelp, levelCompleted, driftFinished) {
        if (isPaused || showFullMap || levelCompleted || driftFinished) {
            clearAllHidInputs()
        } else {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(cameraToastTrigger) {
        if (cameraToastTrigger > 0) {
            kotlinx.coroutines.delay(1450)
            cameraToast = null
        }
    }

    if (showFullMap) {
        BackHandler { showFullMap = false }
    } else if (showKeyboardHelp) {
        BackHandler { showKeyboardHelp = false }
    } else if (showCarPanel) {
        BackHandler { showCarPanel = false }
    } else if (photoMode) {
        BackHandler { photoMode = false }
    }

    DisposableEffect(Unit) {
        audioEngine.engineActive = true
        onDispose {
            audioEngine.engineActive = false
            audioEngine.hornActive = false
            audioEngine.sirenActive = false
            audioEngine.slipAmount = 0f
            audioEngine.nosActive = false
        }
    }

    LaunchedEffect(level.id, level.mode, isPaused, showFullMap, levelCompleted, driftFinished) {
        if (isPaused || showFullMap || levelCompleted || driftFinished) {
            audioEngine.engineActive = false
            audioEngine.sirenActive = false
            audioEngine.slipAmount = 0f
            return@LaunchedEffect
        }
        audioEngine.engineActive = !footState.onFoot

        var lastNanos = 0L
        var uiSyncTimer = 0f
        var fpsAccum = 0f
        var fpsFrames = 0
        var prevBlinkOn = false
        var refuelPopupCooldown = 0f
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
                val rawDt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.25f)
                val dt = rawDt.coerceAtMost(0.05f)
                lastNanos = nanos
                fpsFrames++
                fpsAccum += rawDt
                if (fpsAccum >= 0.5f) {
                    fpsDisplay = (fpsFrames / fpsAccum).toInt().coerceIn(1, 120)
                    fpsFrames = 0
                    fpsAccum = 0f
                }
                pulseTime += dt
                elapsed += dt

                // Authentic relay tick-tock click whenever hazard lights or turn signals blink!
                val anySignal = hazardLights || leftBlinker || rightBlinker
                val blinkNow = ((pulseTime * 2.5f).toInt() % 2) == 0
                if (anySignal && blinkNow != prevBlinkOn) {
                    audioEngine.triggerBlinkerTick(blinkNow)
                }
                prevBlinkOn = blinkNow

                var events = com.example.game.PhysicsStepEvents()
                val combinedHorn = hornActive || kbHorn.value
                if (footState.onFoot) {
                    val kbJoyX = (if (kbRight.value) 1f else 0f) - (if (kbLeft.value) 1f else 0f)
                    val kbJoyY = (if (kbUp.value) 1f else 0f) - (if (kbDown.value) 1f else 0f)
                    PhysicsEngine.stepPlayerOnFoot(
                        foot = footState,
                        joyX = (footJoyX.floatValue + kbJoyX).coerceIn(-1f, 1f),
                        joyY = (footJoyY.floatValue + kbJoyY).coerceIn(-1f, 1f),
                        runHeld = runDown.value || kbShift.value,
                        camYaw = smoothedCamYaw,
                        car = carState,
                        spec = carSpec,
                        level = level,
                        dt = dt
                    )
                    PhysicsEngine.updateTraffic(level.trafficCars, carState, dt, sirenOrHighBeam = (strobeOn && sirenOn) || highBeamDown.value)
                    PhysicsEngine.updateNpcs(level.npcs, carState, dt, honking = combinedHorn || (strobeOn && sirenOn))
                    vfx.update(dt, uiState.weatherMode == WeatherMode.RAIN)

                    audioEngine.engineActive = false
                    audioEngine.rpm = 900f
                    audioEngine.throttle = 0f
                    audioEngine.boostPsi = 0f
                    audioEngine.slipAmount = 0f
                    audioEngine.nosActive = false
                    audioEngine.hornActive = combinedHorn
                    audioEngine.sirenActive = strobeOn && sirenOn
                    carDistPx = hypot(footState.x - carState.x, footState.y - carState.y)
                } else {
                    audioEngine.engineActive = true
                    val brakePressed = brakeDown.value || kbDown.value || mouseRightBrake.value
                    val handbrakePressed = handbrakeDown.value || kbSpace.value
                    // Cancel cruise control if player presses brake or handbrake
                    if ((brakePressed || handbrakePressed) && cruiseTargetPx > 0f) {
                        cruiseTargetPx = 0f
                    }

                    val steer = when {
                        kbLeft.value || kbRight.value ->
                            (if (kbRight.value) 1f else 0f) - (if (kbLeft.value) 1f else 0f)
                        mouseSteerEnabled && abs(mouseSteerValue.floatValue) > 0.01f ->
                            mouseSteerValue.floatValue
                        uiState.steeringMode == SteeringMode.WHEEL ->
                            wheelSteer.floatValue
                        else ->
                            (if (btnRightDown.value) 1f else 0f) - (if (btnLeftDown.value) 1f else 0f)
                    }

                    val input = ControlInput(
                        throttle = if (gasDown.value || kbUp.value) 1f else 0f,
                        brake = if (brakePressed) 1f else 0f,
                        steer = steer,
                        handbrake = handbrakePressed,
                        nos = nosDown.value || kbShift.value,
                        revBlast = revBlastDown.value || kbRev.value,
                        gear = gear,
                        cruiseTargetSpeedPx = cruiseTargetPx,
                        transmissionMode = uiState.transmissionMode,
                        manualGearNum = manualGearNum
                    )

                    events = PhysicsEngine.stepCar(carState, input, carSpec, tuning, level, uiState.weatherMode, vfx, dt)
                    PhysicsEngine.updateTraffic(level.trafficCars, carState, dt, sirenOrHighBeam = (strobeOn && sirenOn) || highBeamDown.value)
                    PhysicsEngine.updateNpcs(level.npcs, carState, dt, honking = combinedHorn || (strobeOn && sirenOn))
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
                    audioEngine.hornActive = combinedHorn
                    audioEngine.sirenActive = strobeOn && sirenOn
                    audioEngine.backfirePower = 0.45f + tuning.backfireLevel * 0.15f
                    carDistPx = 0f
                }

                if (refuelPopupCooldown > 0f) refuelPopupCooldown -= dt
                if (events.refueled && refuelPopupCooldown <= 0f) {
                    refuelPopupCooldown = 1.6f
                    vfx.addPopup(carState.x, carState.y, "YAKIT / NOS / TAMİR!", 0xFF00E676)
                }

                // Active Free-Roam Checkpoint Mission tick
                val activeX = if (footState.onFoot) footState.x else carState.x
                val activeY = if (footState.onFoot) footState.y else carState.y
                if (missionActive && missionWaypoints.isNotEmpty()) {
                    missionTimeLeft -= dt
                    val target = missionWaypoints.getOrNull(missionIndex)
                    if (target != null) {
                        val d = hypot(activeX - target.second.first, activeY - target.second.second)
                        if (d < 85f) {
                            audioEngine.triggerCheckpointChime()
                            if (missionIndex + 1 >= missionWaypoints.size) {
                                viewModel.awardSessionCash(missionRewardCash)
                                vfx.addPopup(activeX, activeY, "GÖREV TAMAM! +₺$missionRewardCash", 0xFFFFD54F)
                                audioEngine.triggerWinChime()
                                showToast("GÖREV TAMAMLANDI! +${formatCash(missionRewardCash)}")
                                missionActive = false
                                missionWaypoints = emptyList()
                            } else {
                                missionIndex++
                                missionTimeLeft += 14f
                                vfx.addPopup(activeX, activeY, "NOKTA GEÇİLDİ! +14 SN", 0xFF00E5FF)
                            }
                        }
                    }
                    if (missionTimeLeft <= 0f && missionActive) {
                        missionActive = false
                        missionWaypoints = emptyList()
                        showToast("SÜRE DOLDU! GÖREV İPTAL")
                    }
                }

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

    val activeMissionCoords: Pair<Float, Float>? = if (missionActive) {
        missionWaypoints.getOrNull(missionIndex)?.second
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CarbonBlack)
            .focusRequester(focusRequester)
            .focusable()
            .onFocusChanged { if (!it.isFocused) clearAllHidInputs() }
            .onPreviewKeyEvent { keyEvent ->
                val isDown = keyEvent.type == KeyEventType.KeyDown
                val isUp = keyEvent.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                val isRepeat = keyEvent.nativeKeyEvent.repeatCount > 0
                hidActive = true

                when (keyEvent.key) {
                    Key.W, Key.DirectionUp -> { kbUp.value = isDown; true }
                    Key.S, Key.DirectionDown -> { kbDown.value = isDown; true }
                    Key.A, Key.DirectionLeft -> { kbLeft.value = isDown; true }
                    Key.D, Key.DirectionRight -> { kbRight.value = isDown; true }
                    Key.Spacebar -> { kbSpace.value = isDown; true }
                    Key.ShiftLeft, Key.ShiftRight -> { kbShift.value = isDown; true }
                    Key.R -> { kbRev.value = isDown; true }
                    Key.H -> {
                        if (isDown && !kbHorn.value) audioEngine.triggerHornBurst(0.28f)
                        kbHorn.value = isDown
                        true
                    }
                    Key.J -> { highBeamDown.value = isDown; true }
                    Key.F -> {
                        if (isDown && !isRepeat) toggleExitEnterCar()
                        true
                    }
                    Key.C -> {
                        if (isDown && !isRepeat) cycleCamera(1)
                        true
                    }
                    Key.M -> {
                        if (isDown && !isRepeat) showFullMap = !showFullMap
                        true
                    }
                    Key.L -> {
                        if (isDown && !isRepeat) {
                            headlightsOn = !headlightsOn
                            showToast(if (headlightsOn) "FARLAR AÇIK" else "FARLAR KAPALI")
                        }
                        true
                    }
                    Key.X -> {
                        if (isDown && !isRepeat) {
                            hazardLights = !hazardLights
                            if (hazardLights) { leftBlinker = false; rightBlinker = false }
                            showToast(if (hazardLights) "DÖRTLÜ AÇIK" else "DÖRTLÜ KAPALI")
                        }
                        true
                    }
                    Key.Q -> {
                        if (isDown && !isRepeat) {
                            leftBlinker = !leftBlinker
                            if (leftBlinker) { rightBlinker = false; hazardLights = false }
                        }
                        true
                    }
                    Key.E -> {
                        if (isDown && !isRepeat) {
                            rightBlinker = !rightBlinker
                            if (rightBlinker) { leftBlinker = false; hazardLights = false }
                        }
                        true
                    }
                    Key.K -> {
                        if (isDown && !isRepeat) {
                            strobeOn = !strobeOn
                            showToast(if (strobeOn) "ÇAKAR AÇIK" else "ÇAKAR KAPALI")
                        }
                        true
                    }
                    Key.B -> {
                        if (isDown && !isRepeat) showCarPanel = !showCarPanel
                        true
                    }
                    Key.G -> {
                        if (isDown && !isRepeat) {
                            val gears = Gear.entries
                            gear = gears[(gear.ordinal + 1) % gears.size]
                            showToast("VİTES: ${gear.label}")
                        }
                        true
                    }
                    Key.One -> { if (isDown && !isRepeat) { gear = Gear.PARK; showToast("VİTES: P") }; true }
                    Key.Two -> { if (isDown && !isRepeat) { gear = Gear.REVERSE; showToast("VİTES: R") }; true }
                    Key.Three -> { if (isDown && !isRepeat) { gear = Gear.NEUTRAL; showToast("VİTES: N") }; true }
                    Key.Four -> { if (isDown && !isRepeat) { gear = Gear.DRIVE; showToast("VİTES: D") }; true }
                    Key.PageUp -> {
                        if (isDown && !isRepeat && uiState.transmissionMode == TransmissionMode.MANUAL) {
                            if (manualGearNum < 6) {
                                manualGearNum++
                                showToast("MANUEL VİTES: $manualGearNum")
                            }
                        }
                        true
                    }
                    Key.PageDown -> {
                        if (isDown && !isRepeat && uiState.transmissionMode == TransmissionMode.MANUAL) {
                            if (manualGearNum > 1) {
                                manualGearNum--
                                showToast("MANUEL VİTES: $manualGearNum")
                            }
                        }
                        true
                    }
                    Key.P -> {
                        if (isDown && !isRepeat) isPaused = !isPaused
                        true
                    }
                    Key.Escape -> {
                        if (isDown && !isRepeat) {
                            when {
                                showKeyboardHelp -> showKeyboardHelp = false
                                showFullMap -> showFullMap = false
                                showCarPanel -> showCarPanel = false
                                photoMode -> photoMode = false
                                else -> isPaused = !isPaused
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
    ) {
        // FULL-SCREEN 3D PERSPECTIVE WORLD CANVAS (supports Touch, Mouse Drag Orbit, Right-Click Brake, Scroll Camera, Mouse Steer)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_canvas")
                .pointerInput(isOnFoot, mouseSteerEnabled) {
                    var lastX: Float? = null
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            when (event.type) {
                                PointerEventType.Press -> {
                                    lastX = change.position.x
                                    if (event.buttons.isSecondaryPressed) {
                                        hidActive = true
                                        mouseRightBrake.value = !isOnFoot
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (!event.buttons.isPrimaryPressed) lastX = null
                                    if (!event.buttons.isSecondaryPressed) mouseRightBrake.value = false
                                }
                                PointerEventType.Move -> {
                                    val curX = change.position.x
                                    if (event.buttons.isPrimaryPressed || isOnFoot && event.buttons.isSecondaryPressed) {
                                        val prev = lastX
                                        if (prev != null) {
                                            smoothedCamYaw += (curX - prev) * 0.0065f
                                        }
                                        lastX = curX
                                    } else {
                                        lastX = null
                                    }
                                    if (mouseSteerEnabled && !isOnFoot && size.width > 0) {
                                        hidActive = true
                                        val norm = ((curX / size.width.toFloat()) * 2f - 1f).coerceIn(-1f, 1f)
                                        mouseSteerValue.floatValue = if (abs(norm) < 0.06f) 0f else norm
                                    } else {
                                        mouseSteerValue.floatValue = 0f
                                    }
                                }
                                PointerEventType.Scroll -> {
                                    val scrollY = change.scrollDelta.y
                                    if (scrollY != 0f) {
                                        hidActive = true
                                        cycleCamera(if (scrollY > 0f) 1 else -1)
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                }
        ) {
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
                leftBlinker = leftBlinker,
                rightBlinker = rightBlinker,
                hazardLights = hazardLights,
                parkingAligned = parkingAligned,
                parkingHoldProgress = telemetry.parkingHoldProgress,
                pulseTime = pulseTime,
                smoothedCamYaw = smoothedCamYaw,
                hornActive = hornActive || kbHorn.value,
                graphicsQuality = uiState.graphicsQuality,
                fogLightsOn = fogLightsOn,
                highBeamOn = highBeamDown.value,
                strobeOn = strobeOn,
                activeCheckpoint = activeMissionCoords,
                footState = footState
            )
        }

        // LANDSCAPE HUD OVERLAY (Hidden in clean Photo Mode)
        if (photoMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(14.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { photoMode = false }
                        .testTag("btn_exit_photo"),
                    color = Color(0xCC0C1118),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.2.dp, TurboCyan)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, null, tint = TurboCyan, modifier = Modifier.size(18.dp))
                        Text("HUD AÇ", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    }
                }
            }
        } else {
        val blinkVisualOn = ((pulseTime * 2.5f).toInt() % 2) == 0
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
                                    GameMode.FREE_ROAM -> if (level.id == 101) "GAZİANTEP" else "YAVUZELİ"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = NitroOrange
                            )
                            Text(formatCash(uiState.profile.cash), style = MaterialTheme.typography.labelSmall, color = CashGold)
                        }
                    }

                    // Prominent Camera Switcher Pill
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val entries = CameraViewMode.entries
                                cameraMode = entries[(cameraMode.ordinal + 1) % entries.size]
                                showToast("KAMERA: ${cameraMode.label.uppercase()}")
                            }
                            .testTag("btn_camera_mode"),
                        color = TurboCyan.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.3.dp, TurboCyan.copy(alpha = 0.78f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Kamera Değiştir", tint = TurboCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = cameraMode.shortTag,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }

                    // Graphics Quality Toggle Pill (ULTRA / NORMAL) + FPS readout
                    val isUltra = uiState.graphicsQuality == GraphicsQuality.ULTRA
                    val fpsColor = when {
                        fpsDisplay >= 50 -> ParkEmerald
                        fpsDisplay >= 30 -> CashGold
                        else -> Color(0xFFFF5252)
                    }
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { viewModel.toggleGraphicsQuality() }
                            .testTag("btn_graphics_quality"),
                        color = if (isUltra) NitroOrange.copy(alpha = 0.22f) else Color(0xCC0C1118),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.2.dp, if (isUltra) NitroOrange.copy(alpha = 0.85f) else AsphaltBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = uiState.graphicsQuality.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                color = if (isUltra) NitroOrange else TextSecondary
                            )
                            Text(
                                text = "$fpsDisplay FPS",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
                                color = fpsColor
                            )
                        }
                    }

                    // ARAÇ Quick Control Drawer Button (Far, Sarı Sis, Çakar, Siren, Zaman, Yağmur, Kontrol, Cruise, Tamir, Foto!)
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { showCarPanel = !showCarPanel }
                            .testTag("btn_car_panel"),
                        color = if (showCarPanel || strobeOn) Color(0xFF00B0FF).copy(alpha = 0.28f) else Color(0xCC0C1118),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.2.dp, if (showCarPanel || strobeOn) TurboCyan else AsphaltBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Araç Ayarları", tint = if (showCarPanel || strobeOn) TurboCyan else TextPrimary, modifier = Modifier.size(18.dp))
                            Text("ARAÇ", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        }
                    }

                    QuickHudIconChip(
                        Icons.Default.Keyboard,
                        "Klavye ve Fare",
                        showKeyboardHelp || hidActive,
                        TurboCyan,
                        { showKeyboardHelp = !showKeyboardHelp },
                        "btn_keyboard_help"
                    )

                    QuickHudIconChip(
                        if (uiState.profile.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        "Ses",
                        uiState.profile.soundEnabled,
                        ParkEmerald,
                        { viewModel.toggleSound() },
                        "btn_sound"
                    )
                }

                // Right: Interactive Minimap + Parking/Drift/Mission Pill
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    if (missionActive && missionWaypoints.isNotEmpty()) {
                        val target = missionWaypoints.getOrNull(missionIndex)
                        val distM = target?.let {
                            val mx = if (isOnFoot) footState.x else carState.x
                            val my = if (isOnFoot) footState.y else carState.y
                            hypot(mx - it.second.first, my - it.second.second).toInt()
                        } ?: 0
                        Surface(
                            color = Color(0xDD0C1520),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF00E5FF))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${missionIndex + 1}/${missionWaypoints.size} • ${missionTimeLeft.toInt()} SN",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF00E5FF)
                                )
                                Text(
                                    "${target?.first ?: ""} (${distM}m)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CashGold,
                                    maxLines = 1
                                )
                            }
                        }
                    } else if (level.mode == GameMode.PARKING) {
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

                    // Tappable Minimap opens full interactive city map
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullMap = true }
                            .testTag("btn_open_map")
                    ) {
                        Canvas(modifier = Modifier.size(84.dp)) {
                            val _tick = frameTick
                            drawMinimap(level, carState, activeMissionCoords, footState)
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
                                    text = if (level.mode == GameMode.FREE_ROAM) {
                                        if (level.id == 101) "GAZİANTEP" else "YAVUZELİ"
                                    } else {
                                        "HARİTA"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // PROMINENT SIGNAL BAR: SOL SİNYAL | DÖRTLÜ | SAĞ SİNYAL | SELEKTÖR (Right below top edge!)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftLit = blinkVisualOn && (leftBlinker || hazardLights)
                val rightLit = blinkVisualOn && (rightBlinker || hazardLights)
                val hazardLit = blinkVisualOn && hazardLights

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val next = !leftBlinker
                            leftBlinker = next
                            if (next) rightBlinker = false
                            showToast(if (next) "SOL SİNYAL AÇIK" else "SOL SİNYAL KAPALI")
                        }
                        .testTag("btn_blinker_left"),
                    color = if (leftLit) Color(0xFF00E676).copy(alpha = 0.38f) else Color(0xCC0C1118),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (leftBlinker) 1.6.dp else 1.dp, if (leftLit) Color(0xFF00E676) else AsphaltBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Sol Sinyal",
                            tint = if (leftLit) Color(0xFF00E676) else TextSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // DÖRTLÜ (4-Way Hazard Lights!)
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            hazardLights = !hazardLights
                            showToast(if (hazardLights) "DÖRTLÜLER AÇIK!" else "DÖRTLÜLER KAPALI")
                        }
                        .testTag("btn_hazards"),
                    color = if (hazardLit) Color(0xFFFF1744).copy(alpha = 0.45f) else if (hazardLights) Color(0xDD4D1206) else Color(0xCC181214),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        if (hazardLights) 2.dp else 1.2.dp,
                        if (hazardLit) Color(0xFFFFD54F) else if (hazardLights) Color(0xFFFF5252) else Color(0xFFFF5252).copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Dörtlü",
                            tint = if (hazardLit) Color(0xFFFFE57F) else Color(0xFFFF5252),
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "DÖRTLÜ",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (hazardLit) Color(0xFFFFF8E1) else TextPrimary
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val next = !rightBlinker
                            rightBlinker = next
                            if (next) leftBlinker = false
                            showToast(if (next) "SAĞ SİNYAL AÇIK" else "SAĞ SİNYAL KAPALI")
                        }
                        .testTag("btn_blinker_right"),
                    color = if (rightLit) Color(0xFF00E676).copy(alpha = 0.38f) else Color(0xCC0C1118),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (rightBlinker) 1.6.dp else 1.dp, if (rightLit) Color(0xFF00E676) else AsphaltBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Sağ Sinyal",
                            tint = if (rightLit) Color(0xFF00E676) else TextSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // SELEKTÖR (Hold High-Beam Xenon Flash!)
                HoldControlButton(
                    onPressedChange = { pressed ->
                        highBeamDown.value = pressed
                        if (pressed) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    },
                    modifier = Modifier.height(48.dp).width(68.dp).testTag("btn_highbeam"),
                    color = Color(0xCC0C1622),
                    activeColor = Color(0xFF00B0FF),
                    borderColor = Color(0xFF00B0FF).copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp)
                ) { isDown ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.Highlight, "Selektör", tint = if (isDown) CarbonBlack else Color(0xFF80D8FF), modifier = Modifier.size(16.dp))
                        Text(
                            "SEL",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isDown) CarbonBlack else TextPrimary
                        )
                    }
                }
            }

            // Toast Banner
            cameraToast?.let { msg ->
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 106.dp),
                    color = Color(0xE60C121C),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.3.dp, TurboCyan)
                ) {
                    Text(
                        msg,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // BOTTOM LANDSCAPE CONTROLS (Driving vs. Walking on foot)
            if (isOnFoot) {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    WalkingJoystickControl(
                        onMoveChange = { x, y ->
                            footJoyX.floatValue = x
                            footJoyY.floatValue = y
                        },
                        sizeDp = 132.dp
                    )

                    Surface(
                        color = Color(0xA60C1118),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, TurboCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(
                            "KAYDIR: KAMERA",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Remote horn button works even while walking outside the car
                        HoldControlButton(
                            onPressedChange = { pressed ->
                                hornActive = pressed
                                if (pressed) {
                                    audioEngine.triggerHornBurst(0.28f)
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            },
                            modifier = Modifier.size(56.dp).testTag("btn_horn_foot"),
                            color = Color(0xDD2E2307),
                            activeColor = CashGold,
                            borderColor = CashGold,
                            shape = RoundedCornerShape(50)
                        ) { isDown ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = "Uzaktan Korna",
                                    tint = if (isDown) CarbonBlack else CashGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "KORNA",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (isDown) CarbonBlack else TextPrimary
                                )
                            }
                        }

                        // Hold to Sprint (KOŞ)
                        HoldControlButton(
                            onPressedChange = { pressed -> runDown.value = pressed },
                            modifier = Modifier.size(62.dp).testTag("btn_run"),
                            color = Color(0xDD10202C),
                            activeColor = TurboCyan,
                            borderColor = TurboCyan,
                            shape = RoundedCornerShape(50)
                        ) { isDown ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.AutoMirrored.Filled.DirectionsRun,
                                    contentDescription = "Koş",
                                    tint = if (isDown) CarbonBlack else TurboCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    "KOŞ",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (isDown) CarbonBlack else TextPrimary
                                )
                            }
                        }

                        // Re-enter car (BİN) button with live distance indicator
                        val canBoard = carDistPx < 130f
                        val distMeters = (carDistPx / 12f).toInt().coerceAtLeast(1)
                        Surface(
                            modifier = Modifier
                                .height(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { toggleExitEnterCar() }
                                .testTag("btn_enter_car"),
                            color = if (canBoard) Color(0xDD0B2D1E) else Color(0xCC241C0A),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.6.dp, if (canBoard) ParkEmerald else CashGold.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.DirectionsCar,
                                    contentDescription = "Arabaya Bin",
                                    tint = if (canBoard) ParkEmerald else CashGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    if (canBoard) "BİN" else "ARABA ${distMeters}m",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            } else {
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            // Free Roam Checkpoint Race Mission Button
                            if (level.mode == GameMode.FREE_ROAM && level.landmarks.size >= 4) {
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (missionActive) {
                                                missionActive = false
                                                missionWaypoints = emptyList()
                                                showToast("GÖREV İPTAL EDİLDİ")
                                            } else {
                                                val chosen = level.landmarks.shuffled().take(5).map {
                                                    it.name to (it.spawnX to it.spawnY)
                                                }
                                                missionWaypoints = chosen
                                                missionIndex = 0
                                                missionTimeLeft = 45f
                                                missionRewardCash = 6000
                                                missionActive = true
                                                audioEngine.triggerCheckpointChime()
                                                showToast("YARIŞ BAŞLADI! 5 NOKTA • ₺6.000")
                                            }
                                        }
                                        .testTag("btn_mission"),
                                    color = if (missionActive) Color(0xFF00E5FF).copy(alpha = 0.28f) else Color(0xCC0D1824),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.3.dp, Color(0xFF00E5FF).copy(alpha = if (missionActive) 1f else 0.6f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.Flag, "Görev", tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                                        Text(
                                            if (missionActive) "İPTAL" else "GÖREV",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }

                            // Exit car (İN) button beside horn
                            Surface(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { toggleExitEnterCar() }
                                    .testTag("btn_exit_car"),
                                color = Color(0xDD10261D),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.3.dp, ParkEmerald.copy(alpha = 0.85f))
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.DirectionsWalk,
                                        contentDescription = "Arabadan İn",
                                        tint = ParkEmerald,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        "İN",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                }
                            }

                            // Prominent thumb-accessible Horn (KORNA) button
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
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (uiState.transmissionMode == TransmissionMode.MANUAL) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color(0xCC1A2330),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, TurboCyan),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clickable {
                                                if (manualGearNum > 1) {
                                                    manualGearNum--
                                                    showToast("VİTES: $manualGearNum")
                                                }
                                            }
                                            .testTag("btn_gear_down")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("-", style = MaterialTheme.typography.titleMedium, color = TurboCyan, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Surface(
                                        color = Color(0xCC1A2330),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, TurboCyan),
                                        modifier = Modifier
                                            .height(42.dp)
                                            .padding(horizontal = 6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("M$manualGearNum", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = CashGold)
                                        }
                                    }
                                    Surface(
                                        color = Color(0xCC1A2330),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, TurboCyan),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clickable {
                                                if (manualGearNum < 6) {
                                                    manualGearNum++
                                                    showToast("VİTES: $manualGearNum")
                                                }
                                            }
                                            .testTag("btn_gear_up")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+", style = MaterialTheme.typography.titleMedium, color = TurboCyan, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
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
        }
        } // end if (!photoMode)

        // ARAÇ KONTROL PANELİ (Sleek side sheet — never blocks the road!)
        if (showCarPanel && !photoMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 60.dp, end = 12.dp, bottom = 12.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Surface(
                    color = Color(0xEB0E141E),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, TurboCyan.copy(alpha = 0.65f)),
                    modifier = Modifier.width(296.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ARAÇ KONTROLLERİ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Surface(
                                color = Color(0xFF232C3C),
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp).clip(CircleShape).clickable { showCarPanel = false }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, "Kapat", tint = TextPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Condition / Fuel / Backfires readout
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("YAKIT: ${(telemetry.fuelAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ParkEmerald)
                            Text("DURUM: ${(telemetry.health * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = if (telemetry.health > 0.5f) TurboCyan else Color(0xFFFF5252))
                            Text("PATLAMA: ${telemetry.backfireCount}", style = MaterialTheme.typography.labelSmall, color = NitroOrange)
                        }

                        // Row 1: Far & Sarı Sis
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CarPanelToggleButton("FAR", Icons.Default.LightMode, headlightsOn, Color(0xFFFFF59D), Modifier.weight(1f)) {
                                headlightsOn = !headlightsOn
                            }
                            CarPanelToggleButton("SARI SİS", Icons.Default.WbIridescent, fogLightsOn, Color(0xFFFFD600), Modifier.weight(1f)) {
                                fogLightsOn = !fogLightsOn
                            }
                        }
                        // Row 2: Çakar & Siren
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CarPanelToggleButton("ÇAKAR", Icons.Default.Warning, strobeOn, Color(0xFFFF1744), Modifier.weight(1f)) {
                                strobeOn = !strobeOn
                                if (!strobeOn) sirenOn = false
                            }
                            CarPanelToggleButton("SİREN", Icons.Default.NotificationsActive, strobeOn && sirenOn, Color(0xFF00B0FF), Modifier.weight(1f)) {
                                if (!strobeOn) strobeOn = true
                                sirenOn = !sirenOn
                            }
                        }
                        // Row 3: Zaman & Yağmur
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CarPanelToggleButton(
                                label = uiState.timeOfDay.label.uppercase(),
                                icon = when (uiState.timeOfDay) {
                                    TimeOfDay.DAY -> Icons.Default.WbSunny
                                    TimeOfDay.SUNSET -> Icons.Default.WbTwilight
                                    TimeOfDay.NIGHT -> Icons.Default.Nightlight
                                },
                                active = true,
                                accent = CashGold,
                                modifier = Modifier.weight(1f)
                            ) { viewModel.cycleTimeOfDay() }
                            CarPanelToggleButton(
                                label = if (uiState.weatherMode == WeatherMode.RAIN) "YAĞMUR" else "AÇIK",
                                icon = Icons.Default.CloudQueue,
                                active = uiState.weatherMode == WeatherMode.RAIN,
                                accent = TurboCyan,
                                modifier = Modifier.weight(1f)
                            ) { viewModel.toggleWeather() }
                        }
                        // Row 4: Direksiyon & Hız Sabitleyici
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CarPanelToggleButton(
                                label = if (uiState.steeringMode == SteeringMode.WHEEL) "DİREKSİYON" else "TUŞLAR",
                                icon = Icons.Default.TouchApp,
                                active = uiState.steeringMode == SteeringMode.WHEEL,
                                accent = TurboCyan,
                                modifier = Modifier.weight(1f)
                            ) { viewModel.toggleSteeringMode() }
                            CarPanelToggleButton(
                                label = if (cruiseTargetPx > 0f) "SABİT ${(cruiseTargetPx * 0.44f).toInt()}" else "HIZ SABİT",
                                icon = Icons.Default.Speed,
                                active = cruiseTargetPx > 0f,
                                accent = ParkEmerald,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (cruiseTargetPx > 0f) {
                                    cruiseTargetPx = 0f
                                    showToast("HIZ SABİTLEME KAPALI")
                                } else if (carState.speedKmh >= 18) {
                                    cruiseTargetPx = carState.speedPx
                                    showToast("SABİTLENDİ: ${carState.speedKmh} KM/H")
                                } else {
                                    showToast("EN AZ 18 KM/H HIZ GEREKLİ")
                                }
                            }
                        }
                        // Row 4.5: Vites Tipi
                        CarPanelToggleButton(
                            label = if (uiState.transmissionMode == TransmissionMode.AUTOMATIC) "OTOMATİK VİTES" else "MANUEL VİTES",
                            icon = Icons.Default.Tune,
                            active = uiState.transmissionMode == TransmissionMode.MANUAL,
                            accent = CashGold,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            viewModel.toggleTransmissionMode()
                            showToast(if (uiState.transmissionMode == TransmissionMode.AUTOMATIC) "MANUEL VİTES AKTİF" else "OTOMATİK VİTES AKTİF")
                        }
                        // Row 5: Tamir & Foto Modu
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CarPanelToggleButton("TAMİR / YOL", Icons.Default.Build, false, ParkEmerald, Modifier.weight(1f)) {
                                carState.health = 1f
                                carState.fuelAmount = 1f
                                carState.nosAmount = 1f
                                carState.vx = 0f
                                carState.vy = 0f
                                carState.angularVel = 0f
                                vfx.addPopup(carState.x, carState.y, "TAMİR EDİLDİ!", 0xFF00E676)
                                audioEngine.triggerCheckpointChime()
                                showCarPanel = false
                            }
                            CarPanelToggleButton("FOTO MODU", Icons.Default.CameraAlt, false, NitroOrange, Modifier.weight(1f)) {
                                showCarPanel = false
                                photoMode = true
                            }
                        }
                    }
                }
            }
        }

        if (showKeyboardHelp && !photoMode) {
            KeyboardMouseHelpOverlay(
                hidActive = hidActive,
                mouseSteerEnabled = mouseSteerEnabled,
                onToggleMouseSteer = { enabled ->
                    mouseSteerEnabled = enabled
                    if (!enabled) mouseSteerValue.floatValue = 0f
                    showToast(if (enabled) "FARE DİREKSİYON AÇIK" else "FARE DİREKSİYON KAPALI")
                },
                onClose = { showKeyboardHelp = false }
            )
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
                                    text = when {
                                        level.mode != GameMode.FREE_ROAM -> level.title.uppercase()
                                        level.id == 101 -> "GAZİANTEP MERKEZ HARİTASI"
                                        else -> "YAVUZELİ HARİTASI • GAZİANTEP"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (level.mode == GameMode.FREE_ROAM) {
                                    FreeRoamMapId.entries.forEach { mapId ->
                                        val isCurrent = (mapId == FreeRoamMapId.GAZIANTEP && level.id == 101) ||
                                            (mapId == FreeRoamMapId.YAVUZELI && level.id != 101)
                                        Surface(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (!isCurrent) {
                                                        viewModel.switchFreeRoamMap(mapId)
                                                    }
                                                    showFullMap = false
                                                }
                                                .testTag("btn_switch_map_${mapId.name.lowercase()}"),
                                            color = if (isCurrent) TurboCyan.copy(alpha = 0.25f) else Color(0xFF1A2230),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                if (isCurrent) 1.5.dp else 1.dp,
                                                if (isCurrent) TurboCyan else AsphaltBorder
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = mapId.shortLabel,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isCurrent) TurboCyan else TextSecondary
                                                )
                                            }
                                        }
                                    }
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
                        }

                        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.weight(1.65f).fillMaxHeight()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val _tick = frameTick
                                    drawFullMap(level, carState, activeMissionCoords, footState)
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
                                                        footState.onFoot = false
                                                        isOnFoot = false
                                                        footJoyX.floatValue = 0f
                                                        footJoyY.floatValue = 0f
                                                        runDown.value = false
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

@Composable
private fun CarPanelToggleButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        color = if (active) accent.copy(alpha = 0.24f) else Color(0xFF1A2230),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(if (active) 1.4.dp else 1.dp, if (active) accent else AsphaltBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else TextSecondary, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                color = if (active) TextPrimary else TextSecondary,
                maxLines = 1
            )
        }
    }
}
