package com.example.firebase

import androidx.annotation.Keep
import com.example.data.CarConfigEntity
import com.example.data.CarTuning
import com.example.data.FreeRoamMapId
import com.example.data.GraphicsQuality
import com.example.data.LevelRecordEntity
import com.example.data.PaintFinish
import com.example.data.PlayerProfileEntity
import com.example.data.SteeringMode
import com.example.data.TimeOfDay
import com.example.data.TransmissionMode
import com.example.data.WeatherMode
import com.example.data.toEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PlayerCloudProfile(
    val userId: String = "",
    val displayName: String = "Sürücü",
    val cash: Long = 20000L,
    val selectedCarId: String = "tofas_sahin",
    val steeringModeName: String = SteeringMode.WHEEL.name,
    val timeOfDayName: String = TimeOfDay.NIGHT.name,
    val weatherModeName: String = WeatherMode.CLEAR.name,
    val soundEnabled: Boolean = true,
    val totalDriftScore: Long = 0L,
    val bestDriftSession: Long = 0L,
    val totalBackfires: Long = 0L,
    val lastDailyClaimDay: Long = 0L,
    val dailyStreak: Long = 0L,
    val activeMapName: String = FreeRoamMapId.YAVUZELI.name,
    val graphicsQualityName: String = GraphicsQuality.ULTRA.name,
    val transmissionModeName: String = TransmissionMode.AUTOMATIC.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): PlayerProfileEntity = PlayerProfileEntity(
        id = 1,
        cash = cash.coerceIn(0L, 100_000_000L).toInt(),
        selectedCarId = selectedCarId.ifBlank { "tofas_sahin" },
        steeringModeName = enumValues<SteeringMode>().firstOrNull { it.name == steeringModeName }?.name ?: SteeringMode.WHEEL.name,
        timeOfDayName = enumValues<TimeOfDay>().firstOrNull { it.name == timeOfDayName }?.name ?: TimeOfDay.NIGHT.name,
        weatherModeName = enumValues<WeatherMode>().firstOrNull { it.name == weatherModeName }?.name ?: WeatherMode.CLEAR.name,
        soundEnabled = soundEnabled,
        totalDriftScore = totalDriftScore.coerceAtLeast(0L),
        bestDriftSession = bestDriftSession.coerceAtLeast(0L).toInt(),
        totalBackfires = totalBackfires.coerceAtLeast(0L).toInt(),
        lastDailyClaimDay = lastDailyClaimDay.coerceAtLeast(0L),
        dailyStreak = dailyStreak.coerceIn(0L, 7L).toInt(),
        activeMapName = enumValues<FreeRoamMapId>().firstOrNull { it.name == activeMapName }?.name ?: FreeRoamMapId.YAVUZELI.name,
        graphicsQualityName = enumValues<GraphicsQuality>().firstOrNull { it.name == graphicsQualityName }?.name ?: GraphicsQuality.ULTRA.name,
        transmissionModeName = enumValues<TransmissionMode>().firstOrNull { it.name == transmissionModeName }?.name ?: TransmissionMode.AUTOMATIC.name
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.trim().ifBlank { "Sürücü" }.take(80),
        "cash" to cash.coerceIn(0L, 100_000_000L),
        "selectedCarId" to selectedCarId.ifBlank { "tofas_sahin" }.take(60),
        "steeringModeName" to (enumValues<SteeringMode>().firstOrNull { it.name == steeringModeName }?.name ?: SteeringMode.WHEEL.name),
        "timeOfDayName" to (enumValues<TimeOfDay>().firstOrNull { it.name == timeOfDayName }?.name ?: TimeOfDay.NIGHT.name),
        "weatherModeName" to (enumValues<WeatherMode>().firstOrNull { it.name == weatherModeName }?.name ?: WeatherMode.CLEAR.name),
        "soundEnabled" to soundEnabled,
        "totalDriftScore" to totalDriftScore.coerceAtLeast(0L),
        "bestDriftSession" to bestDriftSession.coerceAtLeast(0L),
        "totalBackfires" to totalBackfires.coerceAtLeast(0L),
        "lastDailyClaimDay" to lastDailyClaimDay.coerceAtLeast(0L),
        "dailyStreak" to dailyStreak.coerceIn(0L, 7L),
        "activeMapName" to (enumValues<FreeRoamMapId>().firstOrNull { it.name == activeMapName }?.name ?: FreeRoamMapId.YAVUZELI.name),
        "graphicsQualityName" to (enumValues<GraphicsQuality>().firstOrNull { it.name == graphicsQualityName }?.name ?: GraphicsQuality.ULTRA.name),
        "transmissionModeName" to (enumValues<TransmissionMode>().firstOrNull { it.name == transmissionModeName }?.name ?: TransmissionMode.AUTOMATIC.name),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "displayName" to displayName.trim().ifBlank { "Sürücü" }.take(80),
        "cash" to cash.coerceIn(0L, 100_000_000L),
        "selectedCarId" to selectedCarId.ifBlank { "tofas_sahin" }.take(60),
        "steeringModeName" to (enumValues<SteeringMode>().firstOrNull { it.name == steeringModeName }?.name ?: SteeringMode.WHEEL.name),
        "timeOfDayName" to (enumValues<TimeOfDay>().firstOrNull { it.name == timeOfDayName }?.name ?: TimeOfDay.NIGHT.name),
        "weatherModeName" to (enumValues<WeatherMode>().firstOrNull { it.name == weatherModeName }?.name ?: WeatherMode.CLEAR.name),
        "soundEnabled" to soundEnabled,
        "totalDriftScore" to totalDriftScore.coerceAtLeast(0L),
        "bestDriftSession" to bestDriftSession.coerceAtLeast(0L),
        "totalBackfires" to totalBackfires.coerceAtLeast(0L),
        "lastDailyClaimDay" to lastDailyClaimDay.coerceAtLeast(0L),
        "dailyStreak" to dailyStreak.coerceIn(0L, 7L),
        "activeMapName" to (enumValues<FreeRoamMapId>().firstOrNull { it.name == activeMapName }?.name ?: FreeRoamMapId.YAVUZELI.name),
        "graphicsQualityName" to (enumValues<GraphicsQuality>().firstOrNull { it.name == graphicsQualityName }?.name ?: GraphicsQuality.ULTRA.name),
        "transmissionModeName" to (enumValues<TransmissionMode>().firstOrNull { it.name == transmissionModeName }?.name ?: TransmissionMode.AUTOMATIC.name),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun fromEntity(uid: String, displayName: String, entity: PlayerProfileEntity): PlayerCloudProfile =
            PlayerCloudProfile(
                userId = uid,
                displayName = displayName.trim().ifBlank { "Sürücü" }.take(80),
                cash = entity.cash.toLong().coerceIn(0L, 100_000_000L),
                selectedCarId = entity.selectedCarId.ifBlank { "tofas_sahin" }.take(60),
                steeringModeName = entity.steeringModeName,
                timeOfDayName = entity.timeOfDayName,
                weatherModeName = entity.weatherModeName,
                soundEnabled = entity.soundEnabled,
                totalDriftScore = entity.totalDriftScore.coerceAtLeast(0L),
                bestDriftSession = entity.bestDriftSession.toLong().coerceAtLeast(0L),
                totalBackfires = entity.totalBackfires.toLong().coerceAtLeast(0L),
                lastDailyClaimDay = entity.lastDailyClaimDay.coerceAtLeast(0L),
                dailyStreak = entity.dailyStreak.toLong().coerceIn(0L, 7L),
                activeMapName = entity.activeMapName,
                graphicsQualityName = entity.graphicsQualityName,
                transmissionModeName = entity.transmissionModeName
            )
    }
}

@Keep
@IgnoreExtraProperties
data class CarCloudConfig(
    val userId: String = "",
    val carId: String = "",
    val owned: Boolean = false,
    val paintHex: Long = 0xFFE53935L,
    val paintFinishName: String = PaintFinish.METALLIC.name,
    val carbonHood: Boolean = false,
    val exhaustTypeId: Long = 0L,
    val flamePresetId: Long = 0L,
    val backfireLevel: Long = 1L,
    val neonHex: Long = 0L,
    val spoilerTypeId: Long = 0L,
    val rimStyleId: Long = 0L,
    val caliperHex: Long = 0xFFFFC107L,
    val stanceDrop: Double = 0.0,
    val engineLevel: Long = 1L,
    val turboLevel: Long = 1L,
    val brakeLevel: Long = 1L,
    val handlingLevel: Long = 1L,
    val nosLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): CarConfigEntity = CarConfigEntity(
        carId = carId,
        owned = owned,
        paintHex = paintHex,
        paintFinishName = enumValues<PaintFinish>().firstOrNull { it.name == paintFinishName }?.name ?: PaintFinish.METALLIC.name,
        carbonHood = carbonHood,
        exhaustTypeId = exhaustTypeId.coerceIn(0L, 20L).toInt(),
        flamePresetId = flamePresetId.coerceIn(0L, 20L).toInt(),
        backfireLevel = backfireLevel.coerceIn(1L, 5L).toInt(),
        neonHex = neonHex,
        spoilerTypeId = spoilerTypeId.coerceIn(0L, 20L).toInt(),
        rimStyleId = rimStyleId.coerceIn(0L, 20L).toInt(),
        caliperHex = caliperHex,
        stanceDrop = stanceDrop.coerceIn(0.0, 1.0).toFloat(),
        engineLevel = engineLevel.coerceIn(1L, 5L).toInt(),
        turboLevel = turboLevel.coerceIn(1L, 5L).toInt(),
        brakeLevel = brakeLevel.coerceIn(1L, 5L).toInt(),
        handlingLevel = handlingLevel.coerceIn(1L, 5L).toInt(),
        nosLevel = nosLevel.coerceIn(1L, 5L).toInt()
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "carId" to carId,
        "owned" to owned,
        "paintHex" to paintHex,
        "paintFinishName" to (enumValues<PaintFinish>().firstOrNull { it.name == paintFinishName }?.name ?: PaintFinish.METALLIC.name),
        "carbonHood" to carbonHood,
        "exhaustTypeId" to exhaustTypeId.coerceIn(0L, 20L),
        "flamePresetId" to flamePresetId.coerceIn(0L, 20L),
        "backfireLevel" to backfireLevel.coerceIn(1L, 5L),
        "neonHex" to neonHex,
        "spoilerTypeId" to spoilerTypeId.coerceIn(0L, 20L),
        "rimStyleId" to rimStyleId.coerceIn(0L, 20L),
        "caliperHex" to caliperHex,
        "stanceDrop" to stanceDrop.coerceIn(0.0, 1.0),
        "engineLevel" to engineLevel.coerceIn(1L, 5L),
        "turboLevel" to turboLevel.coerceIn(1L, 5L),
        "brakeLevel" to brakeLevel.coerceIn(1L, 5L),
        "handlingLevel" to handlingLevel.coerceIn(1L, 5L),
        "nosLevel" to nosLevel.coerceIn(1L, 5L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "owned" to owned,
        "paintHex" to paintHex,
        "paintFinishName" to (enumValues<PaintFinish>().firstOrNull { it.name == paintFinishName }?.name ?: PaintFinish.METALLIC.name),
        "carbonHood" to carbonHood,
        "exhaustTypeId" to exhaustTypeId.coerceIn(0L, 20L),
        "flamePresetId" to flamePresetId.coerceIn(0L, 20L),
        "backfireLevel" to backfireLevel.coerceIn(1L, 5L),
        "neonHex" to neonHex,
        "spoilerTypeId" to spoilerTypeId.coerceIn(0L, 20L),
        "rimStyleId" to rimStyleId.coerceIn(0L, 20L),
        "caliperHex" to caliperHex,
        "stanceDrop" to stanceDrop.coerceIn(0.0, 1.0),
        "engineLevel" to engineLevel.coerceIn(1L, 5L),
        "turboLevel" to turboLevel.coerceIn(1L, 5L),
        "brakeLevel" to brakeLevel.coerceIn(1L, 5L),
        "handlingLevel" to handlingLevel.coerceIn(1L, 5L),
        "nosLevel" to nosLevel.coerceIn(1L, 5L),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun fromTuning(uid: String, tuning: CarTuning): CarCloudConfig = fromEntity(uid, tuning.toEntity())

        fun fromEntity(uid: String, entity: CarConfigEntity): CarCloudConfig = CarCloudConfig(
            userId = uid,
            carId = entity.carId,
            owned = entity.owned,
            paintHex = entity.paintHex,
            paintFinishName = entity.paintFinishName,
            carbonHood = entity.carbonHood,
            exhaustTypeId = entity.exhaustTypeId.toLong().coerceIn(0L, 20L),
            flamePresetId = entity.flamePresetId.toLong().coerceIn(0L, 20L),
            backfireLevel = entity.backfireLevel.toLong().coerceIn(1L, 5L),
            neonHex = entity.neonHex,
            spoilerTypeId = entity.spoilerTypeId.toLong().coerceIn(0L, 20L),
            rimStyleId = entity.rimStyleId.toLong().coerceIn(0L, 20L),
            caliperHex = entity.caliperHex,
            stanceDrop = entity.stanceDrop.toDouble().coerceIn(0.0, 1.0),
            engineLevel = entity.engineLevel.toLong().coerceIn(1L, 5L),
            turboLevel = entity.turboLevel.toLong().coerceIn(1L, 5L),
            brakeLevel = entity.brakeLevel.toLong().coerceIn(1L, 5L),
            handlingLevel = entity.handlingLevel.toLong().coerceIn(1L, 5L),
            nosLevel = entity.nosLevel.toLong().coerceIn(1L, 5L)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class LevelCloudRecord(
    val userId: String = "",
    val levelId: Long = 0L,
    val bestStars: Long = 0L,
    val bestTimeSec: Double = 0.0,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): LevelRecordEntity = LevelRecordEntity(
        levelId = levelId.coerceIn(0L, 10000L).toInt(),
        bestStars = bestStars.coerceIn(0L, 3L).toInt(),
        bestTimeSec = bestTimeSec.coerceIn(0.0, 10000.0).toFloat(),
        completed = completed
    )

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "levelId" to levelId.coerceIn(0L, 10000L),
        "bestStars" to bestStars.coerceIn(0L, 3L),
        "bestTimeSec" to bestTimeSec.coerceIn(0.0, 10000.0),
        "completed" to completed,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "bestStars" to bestStars.coerceIn(0L, 3L),
        "bestTimeSec" to bestTimeSec.coerceIn(0.0, 10000.0),
        "completed" to completed,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun fromEntity(uid: String, entity: LevelRecordEntity): LevelCloudRecord = LevelCloudRecord(
            userId = uid,
            levelId = entity.levelId.toLong().coerceIn(0L, 10000L),
            bestStars = entity.bestStars.toLong().coerceIn(0L, 3L),
            bestTimeSec = entity.bestTimeSec.toDouble().coerceIn(0.0, 10000.0),
            completed = entity.completed
        )
    }
}
