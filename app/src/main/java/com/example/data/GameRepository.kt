package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: GameDao) {
    val profile: Flow<PlayerProfileEntity?> = dao.observeProfile()

    val carTunings: Flow<Map<String, CarTuning>> = dao.observeCarConfigs().map { list ->
        val map = mutableMapOf<String, CarTuning>()
        CarCatalog.cars.forEach { spec ->
            map[spec.id] = CarTuning(
                carId = spec.id,
                owned = spec.price == 0,
                paintHex = spec.defaultColor,
                exhaustType = if (spec.price == 0) ExhaustType.DUAL_SPORT else ExhaustType.TITANIUM_QUAD,
                backfireLevel = 4
            )
        }
        list.forEach { entity ->
            map[entity.carId] = entity.toTuning()
        }
        map
    }

    val levelRecords: Flow<Map<Int, LevelRecordEntity>> = dao.observeLevelRecords().map { list ->
        list.associateBy { it.levelId }
    }

    suspend fun ensureSeeded() {
        if (dao.getProfile() == null) {
            dao.saveProfile(
                PlayerProfileEntity(
                    id = 1,
                    cash = 20000,
                    selectedCarId = "tofas_sahin",
                    steeringModeName = SteeringMode.WHEEL.name,
                    timeOfDayName = TimeOfDay.NIGHT.name,
                    weatherModeName = WeatherMode.CLEAR.name,
                    soundEnabled = true
                )
            )
        }
        val defaults = CarCatalog.cars.mapIndexed { idx, spec ->
            CarTuning(
                carId = spec.id,
                owned = spec.price == 0,
                paintHex = spec.defaultColor,
                paintFinish = if (spec.id == "tofas_dogan") PaintFinish.METALLIC else PaintFinish.METALLIC,
                carbonHood = spec.id == "valkyrie_hyper" || spec.id == "amg_gt",
                exhaustType = when (spec.id) {
                    "tofas_sahin" -> ExhaustType.TITANIUM_QUAD
                    "tofas_dogan", "valkyrie_hyper" -> ExhaustType.FLAME_BEAST
                    else -> ExhaustType.DUAL_SPORT
                },
                flamePreset = when (spec.id) {
                    "gtr_r35" -> FlamePreset.BLUE_NITRO
                    "tofas_dogan", "valkyrie_hyper" -> FlamePreset.PURPLE_PLASMA
                    else -> FlamePreset.CLASSIC_ORANGE
                },
                backfireLevel = if (spec.id.startsWith("tofas")) 3 else 2,
                neonHex = when (spec.id) {
                    "tofas_sahin" -> 0xFFFF6B1A
                    "tofas_dogan" -> 0xFFD500F9
                    else -> 0x00000000
                },
                spoilerType = when (spec.id) {
                    "tofas_sahin" -> SpoilerType.LIP
                    "tofas_dogan" -> SpoilerType.GT_WING
                    else -> SpoilerType.SPORT
                },
                rimStyle = if (spec.id.startsWith("tofas")) RimStyle.DEEP_DISH else RimStyle.MULTI_SPOKE,
                caliperHex = 0xFFFFC107,
                stanceDrop = if (spec.id.startsWith("tofas")) 0.85f else 0.45f
            ).toEntity()
        }
        dao.insertCarConfigsIgnore(defaults)
    }

    suspend fun currentProfileOrDefault(): PlayerProfileEntity =
        dao.getProfile() ?: PlayerProfileEntity()

    suspend fun updateProfile(transform: (PlayerProfileEntity) -> PlayerProfileEntity) {
        val current = dao.getProfile() ?: PlayerProfileEntity()
        dao.saveProfile(transform(current))
    }

    suspend fun addCash(delta: Int) {
        if (delta == 0) return
        updateProfile { it.copy(cash = (it.cash + delta).coerceAtLeast(0)) }
    }

    suspend fun saveTuning(tuning: CarTuning) {
        dao.saveCarConfig(tuning.toEntity())
    }

    suspend fun saveLevelResult(levelId: Int, stars: Int, timeSec: Float) {
        val existing = dao.getLevelRecord(levelId)
        val newStars = maxOf(existing?.bestStars ?: 0, stars)
        val newTime = if (existing == null || existing.bestTimeSec <= 0f) {
            timeSec
        } else {
            minOf(existing.bestTimeSec, timeSec)
        }
        dao.saveLevelRecord(
            LevelRecordEntity(
                levelId = levelId,
                bestStars = newStars,
                bestTimeSec = newTime,
                completed = true
            )
        )
    }

    suspend fun saveRawProfile(entity: PlayerProfileEntity) {
        dao.saveProfile(entity)
    }

    suspend fun saveRawCarConfig(entity: CarConfigEntity) {
        dao.saveCarConfig(entity)
    }

    suspend fun saveRawLevelRecord(entity: LevelRecordEntity) {
        dao.saveLevelRecord(entity)
    }
}
