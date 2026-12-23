package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CarCatalog
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.ExhaustType
import com.example.data.FlamePreset
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.LevelRecordEntity
import com.example.data.PaintFinish
import com.example.data.ParkingLevelResult
import com.example.data.PlayerProfileEntity
import com.example.data.RimStyle
import com.example.data.ScreenRoute
import com.example.data.SpoilerType
import com.example.data.SteeringMode
import com.example.data.TimeOfDay
import com.example.data.WeatherMode
import com.example.game.GameAudioEngine
import com.example.game.LevelDef
import com.example.game.WorldBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val profile: PlayerProfileEntity = PlayerProfileEntity(),
    val carTunings: Map<String, CarTuning> = emptyMap(),
    val levelRecords: Map<Int, LevelRecordEntity> = emptyMap(),
    val currentRoute: ScreenRoute = ScreenRoute.MENU,
    val activeLevel: LevelDef = WorldBuilder.getParkingLevels().first(),
    val garageCarId: String = "tofas_sahin",
    val garageMessage: String? = null,
    val isReady: Boolean = false
) {
    val selectedCarSpec: CarSpec
        get() = CarCatalog.byId(profile.selectedCarId)

    val selectedCarTuning: CarTuning
        get() = carTunings[profile.selectedCarId] ?: CarTuning(
            carId = profile.selectedCarId,
            owned = true,
            paintHex = selectedCarSpec.defaultColor
        )

    val garageCarSpec: CarSpec
        get() = CarCatalog.byId(garageCarId)

    val garageCarTuning: CarTuning
        get() = carTunings[garageCarId] ?: CarTuning(
            carId = garageCarId,
            owned = garageCarSpec.price == 0,
            paintHex = garageCarSpec.defaultColor
        )

    val steeringMode: SteeringMode
        get() = SteeringMode.entries.find { it.name == profile.steeringModeName } ?: SteeringMode.WHEEL

    val timeOfDay: TimeOfDay
        get() = TimeOfDay.entries.find { it.name == profile.timeOfDayName } ?: TimeOfDay.NIGHT

    val weatherMode: WeatherMode
        get() = WeatherMode.entries.find { it.name == profile.weatherModeName } ?: WeatherMode.CLEAR
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = GameRepository(AppDatabase.getInstance(application).gameDao())
    val audioEngine = GameAudioEngine()
    val parkingLevels: List<LevelDef> = WorldBuilder.getParkingLevels()

    private val _route = MutableStateFlow(ScreenRoute.MENU)
    private val _activeLevel = MutableStateFlow(parkingLevels.first())
    private val _garageCarId = MutableStateFlow("tofas_sahin")
    private val _garageMessage = MutableStateFlow<String?>(null)
    private val _seeded = MutableStateFlow(false)

    val lastParkingResult = MutableStateFlow<ParkingLevelResult?>(null).asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repo.profile,
        repo.carTunings,
        repo.levelRecords,
        _route,
        combine(_activeLevel, _garageCarId, _garageMessage, _seeded) { lvl, gid, msg, s ->
            Quad(lvl, gid, msg, s)
        }
    ) { profile, tunings, records, route, quad ->
        val p = profile ?: PlayerProfileEntity()
        audioEngine.enabled = p.soundEnabled
        MainUiState(
            profile = p,
            carTunings = tunings,
            levelRecords = records,
            currentRoute = route,
            activeLevel = quad.a,
            garageCarId = quad.b,
            garageMessage = quad.c,
            isReady = quad.d
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            _seeded.value = true
        }
        audioEngine.start()
    }

    fun navigateTo(route: ScreenRoute) {
        if (route == ScreenRoute.GARAGE) {
            _garageCarId.value = uiState.value.profile.selectedCarId
            _garageMessage.value = null
        }
        _route.value = route
    }

    fun navigateBack() {
        when (_route.value) {
            ScreenRoute.DRIVING -> {
                audioEngine.engineActive = false
                audioEngine.slipAmount = 0f
                audioEngine.hornActive = false
                val target = if (_activeLevel.value.mode == GameMode.PARKING) {
                    ScreenRoute.LEVEL_SELECT
                } else {
                    ScreenRoute.MENU
                }
                _route.value = target
            }
            ScreenRoute.LEVEL_SELECT, ScreenRoute.GARAGE -> {
                audioEngine.engineActive = false
                _route.value = ScreenRoute.MENU
            }
            ScreenRoute.MENU -> Unit
        }
    }

    fun startParkingLevel(levelId: Int) {
        val lvl = parkingLevels.find { it.id == levelId } ?: parkingLevels.first()
        _activeLevel.value = lvl.copy(obstacles = lvl.obstacles.map { it.copy(cx = it.x, cy = it.y, vx = 0f, vy = 0f) })
        _route.value = ScreenRoute.DRIVING
    }

    fun startFreeRoam() {
        _activeLevel.value = WorldBuilder.buildFreeRoamCity()
        _route.value = ScreenRoute.DRIVING
    }

    fun startDriftArena() {
        _activeLevel.value = WorldBuilder.buildDriftArena()
        _route.value = ScreenRoute.DRIVING
    }

    fun restartActiveLevel() {
        val cur = _activeLevel.value
        when (cur.mode) {
            GameMode.PARKING -> startParkingLevel(cur.id)
            GameMode.FREE_ROAM -> startFreeRoam()
            GameMode.DRIFT_ARENA -> startDriftArena()
        }
    }

    fun selectGarageCar(carId: String) {
        _garageCarId.value = carId
        _garageMessage.value = null
    }

    fun clearGarageMessage() {
        _garageMessage.value = null
    }

    fun buyOrSelectGarageCar() {
        val state = uiState.value
        val spec = state.garageCarSpec
        val tuning = state.garageCarTuning
        viewModelScope.launch {
            if (tuning.owned) {
                repo.updateProfile { it.copy(selectedCarId = spec.id) }
                _garageMessage.value = "${spec.name} seçildi!"
            } else if (state.profile.cash >= spec.price) {
                repo.addCash(-spec.price)
                repo.saveTuning(tuning.copy(owned = true))
                repo.updateProfile { it.copy(selectedCarId = spec.id) }
                audioEngine.triggerWinChime()
                _garageMessage.value = "${spec.name} satın alındı!"
            } else {
                _garageMessage.value = "Yetersiz bakiye!"
            }
        }
    }

    private fun purchaseAndApply(price: Int, message: String, update: (CarTuning) -> CarTuning) {
        val state = uiState.value
        val tuning = state.garageCarTuning
        if (!tuning.owned) {
            _garageMessage.value = "Önce aracı satın al!"
            return
        }
        viewModelScope.launch {
            if (price > 0 && state.profile.cash < price) {
                _garageMessage.value = "Yetersiz bakiye!"
                return@launch
            }
            if (price > 0) repo.addCash(-price)
            repo.saveTuning(update(tuning))
            _garageMessage.value = message
        }
    }

    fun setPaint(hex: Long, price: Int) {
        val cur = uiState.value.garageCarTuning
        if (cur.paintHex == hex) return
        purchaseAndApply(price, "Boya uygulandı!") { it.copy(paintHex = hex) }
    }

    fun setPaintFinish(finish: PaintFinish) {
        purchaseAndApply(0, "${finish.label} kaplama!") { it.copy(paintFinish = finish) }
    }

    fun toggleCarbonHood() {
        val cur = uiState.value.garageCarTuning
        purchaseAndApply(if (cur.carbonHood) 0 else 1800, if (cur.carbonHood) "Klasik kaput" else "Karbon kaput!") {
            it.copy(carbonHood = !it.carbonHood)
        }
    }

    fun setExhaust(exhaust: ExhaustType) {
        val cur = uiState.value.garageCarTuning
        if (cur.exhaustType == exhaust) return
        purchaseAndApply(exhaust.price, "${exhaust.label} takıldı!") { it.copy(exhaustType = exhaust) }
    }

    fun setFlamePreset(preset: FlamePreset) {
        val cur = uiState.value.garageCarTuning
        if (cur.flamePreset == preset) return
        purchaseAndApply(preset.price, "${preset.label} alev aktif!") { it.copy(flamePreset = preset) }
    }

    fun setBackfireLevel(level: Int) {
        val clamped = level.coerceIn(1, 5)
        val cur = uiState.value.garageCarTuning
        if (!cur.owned) return
        viewModelScope.launch {
            repo.saveTuning(cur.copy(backfireLevel = clamped))
        }
    }

    fun setNeon(hex: Long, price: Int) {
        val cur = uiState.value.garageCarTuning
        if (cur.neonHex == hex) return
        purchaseAndApply(price, if (hex == 0L) "Neon kapatıldı" else "Neon takıldı!") { it.copy(neonHex = hex) }
    }

    fun setSpoiler(spoiler: SpoilerType) {
        val cur = uiState.value.garageCarTuning
        if (cur.spoilerType == spoiler) return
        purchaseAndApply(spoiler.price, "${spoiler.label} takıldı!") { it.copy(spoilerType = spoiler) }
    }

    fun setRimStyle(rim: RimStyle) {
        val cur = uiState.value.garageCarTuning
        if (cur.rimStyle == rim) return
        purchaseAndApply(rim.price, "${rim.label} takıldı!") { it.copy(rimStyle = rim) }
    }

    fun setCaliperColor(hex: Long) {
        purchaseAndApply(0, "Kaliper boyandı!") { it.copy(caliperHex = hex) }
    }

    fun setStanceDrop(drop: Float) {
        val cur = uiState.value.garageCarTuning
        if (!cur.owned) return
        viewModelScope.launch {
            repo.saveTuning(cur.copy(stanceDrop = drop.coerceIn(0f, 1f)))
        }
    }

    fun upgradeStat(statKey: String) {
        val cur = uiState.value.garageCarTuning
        val level = when (statKey) {
            "engine" -> cur.engineLevel
            "turbo" -> cur.turboLevel
            "brake" -> cur.brakeLevel
            "handling" -> cur.handlingLevel
            "nos" -> cur.nosLevel
            else -> 5
        }
        if (level >= 5) {
            _garageMessage.value = "Maksimum seviye!"
            return
        }
        val cost = 2000 * level
        purchaseAndApply(cost, "Seviye ${level + 1} yükseltildi!") {
            when (statKey) {
                "engine" -> it.copy(engineLevel = it.engineLevel + 1)
                "turbo" -> it.copy(turboLevel = it.turboLevel + 1)
                "brake" -> it.copy(brakeLevel = it.brakeLevel + 1)
                "handling" -> it.copy(handlingLevel = it.handlingLevel + 1)
                "nos" -> it.copy(nosLevel = it.nosLevel + 1)
                else -> it
            }
        }
    }

    fun cycleTimeOfDay() {
        val next = when (uiState.value.timeOfDay) {
            TimeOfDay.DAY -> TimeOfDay.SUNSET
            TimeOfDay.SUNSET -> TimeOfDay.NIGHT
            TimeOfDay.NIGHT -> TimeOfDay.DAY
        }
        viewModelScope.launch {
            repo.updateProfile { it.copy(timeOfDayName = next.name) }
        }
    }

    fun toggleWeather() {
        val next = if (uiState.value.weatherMode == WeatherMode.CLEAR) WeatherMode.RAIN else WeatherMode.CLEAR
        viewModelScope.launch {
            repo.updateProfile { it.copy(weatherModeName = next.name) }
        }
    }

    fun toggleSteeringMode() {
        val next = if (uiState.value.steeringMode == SteeringMode.WHEEL) SteeringMode.BUTTONS else SteeringMode.WHEEL
        viewModelScope.launch {
            repo.updateProfile { it.copy(steeringModeName = next.name) }
        }
    }

    fun toggleSound() {
        val next = !uiState.value.profile.soundEnabled
        audioEngine.enabled = next
        viewModelScope.launch {
            repo.updateProfile { it.copy(soundEnabled = next) }
        }
    }

    fun awardSessionCash(amount: Int) {
        if (amount <= 0) return
        viewModelScope.launch {
            repo.addCash(amount)
        }
    }

    fun recordParkingComplete(levelId: Int, stars: Int, timeSec: Float, rewardCash: Int) {
        viewModelScope.launch {
            repo.saveLevelResult(levelId, stars, timeSec)
            repo.addCash(rewardCash)
        }
    }

    fun recordDriftComplete(score: Int, cashReward: Int) {
        viewModelScope.launch {
            repo.addCash(cashReward)
            repo.updateProfile {
                it.copy(
                    totalDriftScore = it.totalDriftScore + score,
                    bestDriftSession = maxOf(it.bestDriftSession, score)
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
