package com.example.data

import androidx.compose.ui.graphics.Color

enum class ScreenRoute {
    MENU,
    LEVEL_SELECT,
    GARAGE,
    DRIVING
}

enum class GameMode {
    PARKING,
    FREE_ROAM,
    DRIFT_ARENA
}

enum class Gear(val label: String) {
    PARK("P"),
    REVERSE("R"),
    NEUTRAL("N"),
    DRIVE("D")
}

enum class TimeOfDay(val label: String) {
    DAY("Gündüz"),
    SUNSET("Gün Batımı"),
    NIGHT("Gece")
}

enum class WeatherMode(val label: String) {
    CLEAR("Açık"),
    RAIN("Yağmur")
}

enum class SteeringMode(val label: String) {
    WHEEL("Direksiyon"),
    BUTTONS("Tuşlar")
}

enum class CameraViewMode(val label: String, val shortTag: String) {
    CHASE_3D("3D Takip", "TAKİP"),
    FAR_3D("3D Uzak", "UZAK"),
    HOOD_3D("Kaput Kamerası", "KAPUT"),
    COCKPIT_3D("Kokpit / İç", "KOKPİT"),
    TOP_DOWN("Kuş Bakışı", "ÜST")
}

enum class FreeRoamMapId(val title: String, val shortLabel: String, val subtitle: String) {
    YAVUZELI("Yavuzeli Haritası", "YAVUZELİ", "Rumkale, Saat Kulesi & D850"),
    GAZIANTEP("Gaziantep Merkez", "GAZİANTEP", "Kale, Alleben Göleti & İpekyolu")
}

enum class GraphicsQuality(val label: String) {
    ULTRA("ULTRA"),
    NORMAL("NORMAL")
}

enum class TransmissionMode(val label: String) {
    AUTOMATIC("Otomatik"),
    MANUAL("Manuel")
}

object DailyRewardSchedule {
    val rewards = listOf(2500, 4000, 6000, 8500, 12000, 16500, 25000)

    fun rewardForDay(dayNumber: Int): Int {
        val idx = (dayNumber - 1).coerceIn(0, rewards.lastIndex)
        return rewards[idx]
    }

    fun currentEpochDay(): Long = java.util.concurrent.TimeUnit.MILLISECONDS.toDays(
        System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())
    )
}

data class DailyRewardStatus(
    val canClaim: Boolean = false,
    val nextDayNumber: Int = 1, // 1..7
    val rewardCash: Int = DailyRewardSchedule.rewards.first(),
    val streakWasReset: Boolean = false,
    val currentStreak: Int = 0
)

enum class PaintFinish(val label: String) {
    METALLIC("Metalik"),
    MATTE("Mat"),
    CHROME("Krom")
}

enum class CarBodyStyle {
    TOFAS_BOXY,
    SEDAN,
    JDM_COUPE,
    DRIFT_WIDEBODY,
    WAGON,
    GT_LONGHOOD,
    HYPERCAR
}

enum class ExhaustType(
    val id: Int,
    val label: String,
    val price: Int,
    val tipCount: Int,
    val flameScale: Float,
    val sideExit: Boolean = false
) {
    STOCK(0, "Stok Tek", 0, 1, 0.50f),
    DUAL_SPORT(1, "Spor Çift", 2500, 2, 0.72f),
    TITANIUM_QUAD(2, "Titanium Quad", 6000, 4, 0.88f),
    SIDE_TURBO(3, "Yan Çıkış Turbo", 9500, 2, 0.98f, sideExit = true),
    FLAME_BEAST(4, "Varex Performans", 15000, 4, 1.15f)
}

enum class FlamePreset(
    val id: Int,
    val label: String,
    val price: Int,
    val coreHex: Long,
    val midHex: Long,
    val outerHex: Long,
    val glowHex: Long
) {
    CLASSIC_ORANGE(0, "Ateş Turuncu", 0, 0xFFFFFFFF, 0xFFFFD54F, 0xFFFF3D00, 0xFFFF6D00),
    BLUE_NITRO(1, "Nitro Mavi", 2000, 0xFFFFFFFF, 0xFF80E5FF, 0xFF0066FF, 0xFF00B8FF),
    PURPLE_PLASMA(2, "Plazma Mor", 3500, 0xFFFFFFFF, 0xFFEA80FC, 0xFF7B1FA2, 0xFFD500F9),
    TOXIC_GREEN(3, "Zehir Yeşil", 3500, 0xFFFFFFFF, 0xFFB9F6CA, 0xFF00C853, 0xFF00E676),
    DEVIL_RED(4, "Şeytan Kızıl", 5000, 0xFFFFEBEE, 0xFFFF5252, 0xFFB71C1C, 0xFFFF1744)
}

enum class SpoilerType(val id: Int, val label: String, val price: Int) {
    NONE(0, "Yok", 0),
    LIP(1, "Ducktail Lip", 1500),
    SPORT(2, "Spor Kanat", 3500),
    GT_WING(3, "Büyük GT Wing", 6500)
}

enum class RimStyle(val id: Int, val label: String, val price: Int) {
    STOCK(0, "Klasik 5-Kol", 0),
    MULTI_SPOKE(1, "BBS Çok Kollu", 2000),
    DEEP_DISH(2, "Drift Ofset", 3800),
    CARBON_AERO(3, "Aero Disk", 5500)
}

data class PaintSwatch(val hex: Long, val label: String, val price: Int = 0)

object CarCatalog {
    val paints = listOf(
        PaintSwatch(0xFFE5E9F0, "İnci Beyaz", 0),
        PaintSwatch(0xFF1E242E, "Gece Siyah", 0),
        PaintSwatch(0xFFD92638, "Yarış Kızıl", 800),
        PaintSwatch(0xFF0088EE, "Elektrik Mavi", 1000),
        PaintSwatch(0xFF6B7482, "Nardo Gri", 1200),
        PaintSwatch(0xFFFF6B1A, "Gün Batımı", 1500),
        PaintSwatch(0xFF00B86B, "Zümrüt Yeşil", 1800),
        PaintSwatch(0xFF8E24AA, "Gece Moru", 2200),
        PaintSwatch(0xFFD4AF37, "Altın Bronz", 3000),
        PaintSwatch(0xFF76FF03, "Asit Yeşil", 2500)
    )

    val neonColors = listOf(
        PaintSwatch(0x00000000, "Kapalı", 0),
        PaintSwatch(0xFF00D4FF, "Turkuaz", 1800),
        PaintSwatch(0xFFFF6B1A, "Turuncu", 1800),
        PaintSwatch(0xFFFF1744, "Kırmızı", 2000),
        PaintSwatch(0xFF00E676, "Neon Yeşil", 2000),
        PaintSwatch(0xFFD500F9, "Mor", 2500),
        PaintSwatch(0xFFFFEA00, "Sarı", 2000)
    )

    val caliperColors = listOf(
        0xFFE53935L,
        0xFFFFC107L,
        0xFF00B0FFL,
        0xFF00E676L,
        0xFFECEFF1L
    )

    val cars = listOf(
        CarSpec(
            id = "tofas_sahin",
            name = "Tofaş Şahin SLX",
            category = "Efsane Sokak",
            bodyStyle = CarBodyStyle.TOFAS_BOXY,
            price = 0,
            length = 93f,
            width = 43f,
            baseMaxSpeed = 430f,
            baseAccel = 295f,
            baseGrip = 0.85f,
            baseDriftFactor = 1.28f,
            baseHorsepower = 195,
            defaultColor = 0xFFE5E9F0 // Classic Şahin White!
        ),
        CarSpec(
            id = "ege_sedan",
            name = "Ege E36 Turbo",
            category = "Euro Drift",
            bodyStyle = CarBodyStyle.SEDAN,
            price = 9500,
            length = 92f,
            width = 44f,
            baseMaxSpeed = 455f,
            baseAccel = 310f,
            baseGrip = 0.88f,
            baseDriftFactor = 1.15f,
            baseHorsepower = 310,
            defaultColor = 0xFFD92638
        ),
        CarSpec(
            id = "tofas_dogan",
            name = "Tofaş Doğan SLX Mod",
            category = "Varex Turbo",
            bodyStyle = CarBodyStyle.TOFAS_BOXY,
            price = 14500,
            length = 95f,
            width = 45f,
            baseMaxSpeed = 490f,
            baseAccel = 345f,
            baseGrip = 0.83f,
            baseDriftFactor = 1.42f,
            baseHorsepower = 410,
            defaultColor = 0xFF8E24AA // Iconic tuned metallic Bordo/Purple!
        ),
        CarSpec(
            id = "gtr_r35",
            name = "Kuro R35 Nismo",
            category = "JDM Canavarı",
            bodyStyle = CarBodyStyle.JDM_COUPE,
            price = 22000,
            length = 96f,
            width = 47f,
            baseMaxSpeed = 525f,
            baseAccel = 365f,
            baseGrip = 0.94f,
            baseDriftFactor = 1.12f,
            baseHorsepower = 600,
            defaultColor = 0xFF0088EE
        ),
        CarSpec(
            id = "m4_drift",
            name = "Bavaria M4 Wide",
            category = "Drift Ustası",
            bodyStyle = CarBodyStyle.DRIFT_WIDEBODY,
            price = 32000,
            length = 95f,
            width = 49f,
            baseMaxSpeed = 515f,
            baseAccel = 355f,
            baseGrip = 0.84f,
            baseDriftFactor = 1.35f,
            baseHorsepower = 560,
            defaultColor = 0xFF00B86B
        ),
        CarSpec(
            id = "rs6_avant",
            name = "Vortex RS6 Avant",
            category = "Sleeper Wagon",
            bodyStyle = CarBodyStyle.WAGON,
            price = 42000,
            length = 102f,
            width = 47f,
            baseMaxSpeed = 540f,
            baseAccel = 385f,
            baseGrip = 0.95f,
            baseDriftFactor = 0.98f,
            baseHorsepower = 680,
            defaultColor = 0xFF6B7482
        ),
        CarSpec(
            id = "amg_gt",
            name = "Sturm GT-R V8",
            category = "Pist Makinesi",
            bodyStyle = CarBodyStyle.GT_LONGHOOD,
            price = 56000,
            length = 98f,
            width = 48f,
            baseMaxSpeed = 570f,
            baseAccel = 415f,
            baseGrip = 0.92f,
            baseDriftFactor = 1.24f,
            baseHorsepower = 730,
            defaultColor = 0xFFFF6B1A
        ),
        CarSpec(
            id = "valkyrie_hyper",
            name = "Apex Hyper X",
            category = "Hiper Otomobil",
            bodyStyle = CarBodyStyle.HYPERCAR,
            price = 88000,
            length = 100f,
            width = 50f,
            baseMaxSpeed = 645f,
            baseAccel = 485f,
            baseGrip = 0.98f,
            baseDriftFactor = 1.16f,
            baseHorsepower = 1120,
            defaultColor = 0xFF1E242E
        )
    )

    fun byId(id: String): CarSpec = cars.find { it.id == id } ?: cars.first()
}

data class CarSpec(
    val id: String,
    val name: String,
    val category: String,
    val bodyStyle: CarBodyStyle,
    val price: Int,
    val length: Float,
    val width: Float,
    val baseMaxSpeed: Float,
    val baseAccel: Float,
    val baseGrip: Float,
    val baseDriftFactor: Float,
    val baseHorsepower: Int,
    val defaultColor: Long
) {
    fun effectiveHorsepower(engineLvl: Int, turboLvl: Int): Int {
        return (baseHorsepower * (1f + (engineLvl - 1) * 0.16f + (turboLvl - 1) * 0.14f)).toInt()
    }

    fun effectiveMaxSpeed(engineLvl: Int, turboLvl: Int): Float {
        return baseMaxSpeed * (1f + (engineLvl - 1) * 0.08f + (turboLvl - 1) * 0.06f)
    }

    fun effectiveAccel(engineLvl: Int, turboLvl: Int): Float {
        return baseAccel * (1f + (engineLvl - 1) * 0.12f + (turboLvl - 1) * 0.1f)
    }
}

data class CarTuning(
    val carId: String = "tofas_sahin",
    val owned: Boolean = false,
    val paintHex: Long = 0xFFE5E9F0,
    val paintFinish: PaintFinish = PaintFinish.METALLIC,
    val carbonHood: Boolean = false,
    val exhaustType: ExhaustType = ExhaustType.DUAL_SPORT,
    val flamePreset: FlamePreset = FlamePreset.CLASSIC_ORANGE,
    val backfireLevel: Int = 4, // 1..5 exaggerated exhaust intensity!
    val neonHex: Long = 0x00000000,
    val spoilerType: SpoilerType = SpoilerType.NONE,
    val rimStyle: RimStyle = RimStyle.STOCK,
    val caliperHex: Long = 0xFFE53935,
    val stanceDrop: Float = 0.35f, // 0..1 visual shadow tightness + camber flare
    val engineLevel: Int = 1,
    val turboLevel: Int = 1,
    val brakeLevel: Int = 1,
    val handlingLevel: Int = 1,
    val nosLevel: Int = 1
) {
    val paintColor: Color get() = Color(paintHex)
    val neonColor: Color get() = Color(neonHex)
    val caliperColor: Color get() = Color(caliperHex)
    val hasNeon: Boolean get() = (neonHex ushr 24) > 0
}

data class HudTelemetry(
    val speedKmh: Int = 0,
    val rpm: Float = 900f,
    val maxRpm: Float = 8500f,
    val gear: Gear = Gear.DRIVE,
    val forwardGearNum: Int = 1,
    val boostPsi: Float = 0f,
    val nosAmount: Float = 1f,
    val fuelAmount: Float = 1f,
    val isDrifting: Boolean = false,
    val driftScore: Int = 0,
    val driftBanked: Int = 0,
    val driftCombo: Int = 1,
    val driftTimeLeft: Float = 90f,
    val cashEarnedInSession: Int = 0,
    val backfireCount: Int = 0,
    val collisionCount: Int = 0,
    val health: Float = 1f,
    val parkingDistance: Float = 999f,
    val parkingAngleDiffDeg: Float = 90f,
    val isInsideParkingBay: Boolean = false,
    val parkingHoldProgress: Float = 0f,
    val elapsedTime: Float = 0f,
    val headlightsOn: Boolean = true,
    val leftBlinker: Boolean = false,
    val rightBlinker: Boolean = false,
    val hazardLights: Boolean = false,
    val speedTrapFlash: Int = 0,
    val statusBanner: String? = null
)

data class ParkingLevelResult(
    val levelId: Int,
    val stars: Int,
    val timeSec: Float,
    val collisions: Int,
    val rewardCash: Int
)

fun formatCash(amount: Int): String {
    val s = amount.toString()
    val sb = StringBuilder()
    var count = 0
    for (i in s.length - 1 downTo 0) {
        if (count > 0 && count % 3 == 0) sb.append('.')
        sb.append(s[i])
        count++
    }
    return "₺${sb.reverse()}"
}
