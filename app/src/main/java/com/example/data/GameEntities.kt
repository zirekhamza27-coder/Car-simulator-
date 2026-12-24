package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val cash: Int = 20000,
    val selectedCarId: String = "tofas_sahin",
    val steeringModeName: String = SteeringMode.WHEEL.name,
    val timeOfDayName: String = TimeOfDay.NIGHT.name,
    val weatherModeName: String = WeatherMode.CLEAR.name,
    val soundEnabled: Boolean = true,
    val totalDriftScore: Long = 0L,
    val bestDriftSession: Int = 0,
    val totalBackfires: Int = 0,
    val lastDailyClaimDay: Long = 0L,
    val dailyStreak: Int = 0,
    val activeMapName: String = FreeRoamMapId.YAVUZELI.name,
    val graphicsQualityName: String = GraphicsQuality.ULTRA.name,
    val transmissionModeName: String = TransmissionMode.AUTOMATIC.name
)

@Entity(tableName = "car_configs")
data class CarConfigEntity(
    @PrimaryKey val carId: String,
    val owned: Boolean,
    val paintHex: Long,
    val paintFinishName: String,
    val carbonHood: Boolean,
    val exhaustTypeId: Int,
    val flamePresetId: Int,
    val backfireLevel: Int,
    val neonHex: Long,
    val spoilerTypeId: Int,
    val rimStyleId: Int,
    val caliperHex: Long,
    val stanceDrop: Float,
    val engineLevel: Int,
    val turboLevel: Int,
    val brakeLevel: Int,
    val handlingLevel: Int,
    val nosLevel: Int
) {
    fun toTuning(): CarTuning = CarTuning(
        carId = carId,
        owned = owned,
        paintHex = paintHex,
        paintFinish = PaintFinish.entries.find { it.name == paintFinishName } ?: PaintFinish.METALLIC,
        carbonHood = carbonHood,
        exhaustType = ExhaustType.entries.find { it.id == exhaustTypeId } ?: ExhaustType.DUAL_SPORT,
        flamePreset = FlamePreset.entries.find { it.id == flamePresetId } ?: FlamePreset.CLASSIC_ORANGE,
        backfireLevel = backfireLevel.coerceIn(1, 5),
        neonHex = neonHex,
        spoilerType = SpoilerType.entries.find { it.id == spoilerTypeId } ?: SpoilerType.NONE,
        rimStyle = RimStyle.entries.find { it.id == rimStyleId } ?: RimStyle.STOCK,
        caliperHex = caliperHex,
        stanceDrop = stanceDrop.coerceIn(0f, 1f),
        engineLevel = engineLevel.coerceIn(1, 5),
        turboLevel = turboLevel.coerceIn(1, 5),
        brakeLevel = brakeLevel.coerceIn(1, 5),
        handlingLevel = handlingLevel.coerceIn(1, 5),
        nosLevel = nosLevel.coerceIn(1, 5)
    )
}

fun CarTuning.toEntity(): CarConfigEntity = CarConfigEntity(
    carId = carId,
    owned = owned,
    paintHex = paintHex,
    paintFinishName = paintFinish.name,
    carbonHood = carbonHood,
    exhaustTypeId = exhaustType.id,
    flamePresetId = flamePreset.id,
    backfireLevel = backfireLevel,
    neonHex = neonHex,
    spoilerTypeId = spoilerType.id,
    rimStyleId = rimStyle.id,
    caliperHex = caliperHex,
    stanceDrop = stanceDrop,
    engineLevel = engineLevel,
    turboLevel = turboLevel,
    brakeLevel = brakeLevel,
    handlingLevel = handlingLevel,
    nosLevel = nosLevel
)

@Entity(tableName = "level_records")
data class LevelRecordEntity(
    @PrimaryKey val levelId: Int,
    val bestStars: Int,
    val bestTimeSec: Float,
    val completed: Boolean
)
