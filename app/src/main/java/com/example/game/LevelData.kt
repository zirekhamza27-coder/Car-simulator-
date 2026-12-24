package com.example.game

import com.example.data.GameMode
import kotlin.math.PI

enum class ObstacleType {
    BUILDING,
    WALL,
    PARKED_CAR,
    CURB,
    CONE,
    TREE,
    LAMP_POST
}

data class WorldObstacle(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val angle: Float = 0f,
    val type: ObstacleType,
    val colorHex: Long = 0xFF283142,
    val isDynamicCone: Boolean = type == ObstacleType.CONE,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var cx: Float = x,
    var cy: Float = y,
    val heightExtrude: Float = 26f,
    val landmarkKind: String? = null
)

data class ParkingSpot(
    val x: Float,
    val y: Float,
    val width: Float = 66f,
    val length: Float = 122f,
    val angle: Float = 0f // radians: 0 = pointing right, -PI/2 = pointing up
)

data class RoadStrip(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val horizontal: Boolean = true,
    val hasCrosswalkStart: Boolean = false,
    val hasCrosswalkEnd: Boolean = false,
    val label: String = ""
)

data class WaterZone(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val label: String
)

data class MapLandmark(
    val name: String,
    val x: Float,
    val y: Float,
    val spawnX: Float = x,
    val spawnY: Float = y,
    val spawnAngle: Float = (-PI / 2).toFloat(),
    val colorHex: Long = 0xFF00D4FF
)

data class SpeedTrap(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val label: String,
    var cooldown: Float = 0f
)

data class FuelZone(
    val x: Float,
    val y: Float,
    val radius: Float = 75f
)

data class DriftClipZone(
    val x: Float,
    val y: Float,
    val radius: Float = 95f,
    val label: String = "DRİFT"
)

data class TrafficWaypoint(
    val x: Float,
    val y: Float
)

enum class DriverSkill {
    GOOD,
    NORMAL,
    BAD
}

data class TrafficCar(
    var x: Float,
    var y: Float,
    var angle: Float,
    var speed: Float,
    val targetSpeed: Float,
    val colorHex: Long,
    val path: List<TrafficWaypoint>,
    var waypointIdx: Int = 1,
    val length: Float = 88f,
    val width: Float = 42f,
    var braking: Boolean = false,
    val driverSkill: DriverSkill = DriverSkill.GOOD,
    var swervePhase: Float = 0f,
    var hazardTimer: Float = 0f
)

data class PedestrianNpc(
    var x: Float,
    var y: Float,
    var angle: Float,
    val speed: Float,
    val shirtColorHex: Long,
    val pantsColorHex: Long,
    val skinColorHex: Long = 0xFFE0B693,
    val path: List<TrafficWaypoint>,
    var waypointIdx: Int = 1,
    var walkPhase: Float = 0f,
    var scaredTimer: Float = 0f
)

data class LevelDef(
    val id: Int,
    val title: String,
    val subtitle: String,
    val mode: GameMode,
    val difficulty: Int, // 1..3
    val rewardCash: Int,
    val worldWidth: Float,
    val worldHeight: Float,
    val spawnX: Float,
    val spawnY: Float,
    val spawnAngle: Float, // radians
    val parkingSpot: ParkingSpot? = null,
    val roads: List<RoadStrip> = emptyList(),
    val obstacles: List<WorldObstacle> = emptyList(),
    val trafficCars: List<TrafficCar> = emptyList(),
    val npcs: List<PedestrianNpc> = emptyList(),
    val speedTraps: List<SpeedTrap> = emptyList(),
    val fuelZones: List<FuelZone> = emptyList(),
    val driftZones: List<DriftClipZone> = emptyList(),
    val surfaceLines: List<ParkingSpot> = emptyList(), // painted empty bays for realism
    val waterZones: List<WaterZone> = emptyList(),
    val landmarks: List<MapLandmark> = emptyList()
)

object WorldBuilder {

    private fun cloneObstacles(list: List<WorldObstacle>): List<WorldObstacle> =
        list.map { it.copy(cx = it.x, cy = it.y) }

    fun getParkingLevels(): List<LevelDef> = listOf(
        // Level 1: Straight Forward Easy Park
        LevelDef(
            id = 1,
            title = "İlk Park",
            subtitle = "Düz ileri park alanına gir",
            mode = GameMode.PARKING,
            difficulty = 1,
            rewardCash = 2000,
            worldWidth = 1000f,
            worldHeight = 900f,
            spawnX = 500f,
            spawnY = 670f,
            spawnAngle = (-PI / 2).toFloat(),
            parkingSpot = ParkingSpot(x = 500f, y = 260f, width = 76f, length = 132f, angle = (-PI / 2).toFloat()),
            surfaceLines = listOf(
                ParkingSpot(390f, 260f, 74f, 130f, (-PI / 2).toFloat()),
                ParkingSpot(610f, 260f, 74f, 130f, (-PI / 2).toFloat()),
                ParkingSpot(280f, 260f, 74f, 130f, (-PI / 2).toFloat()),
                ParkingSpot(720f, 260f, 74f, 130f, (-PI / 2).toFloat())
            ),
            obstacles = cloneObstacles(
                arenaWalls(1000f, 900f) + listOf(
                    parkedCar(390f, 260f, (-PI / 2).toFloat(), 0xFF3949AB),
                    parkedCar(610f, 260f, (-PI / 2).toFloat(), 0xFF455A64),
                    parkedCar(280f, 260f, (-PI / 2).toFloat(), 0xFFE65100),
                    cone(448f, 440f), cone(552f, 440f),
                    lamp(200f, 160f), lamp(800f, 160f), lamp(200f, 700f), lamp(800f, 700f)
                )
            )
        ),
        // Level 2: Reverse Bay Parking
        LevelDef(
            id = 2,
            title = "Geri Park",
            subtitle = "R vitesine al ve geri yanaş",
            mode = GameMode.PARKING,
            difficulty = 1,
            rewardCash = 2600,
            worldWidth = 1050f,
            worldHeight = 950f,
            spawnX = 525f,
            spawnY = 580f,
            spawnAngle = (PI / 2).toFloat(),
            parkingSpot = ParkingSpot(x = 525f, y = 260f, width = 72f, length = 128f, angle = (PI / 2).toFloat()),
            surfaceLines = listOf(
                ParkingSpot(415f, 260f, 70f, 126f, (PI / 2).toFloat()),
                ParkingSpot(635f, 260f, 70f, 126f, (PI / 2).toFloat())
            ),
            obstacles = cloneObstacles(
                arenaWalls(1050f, 950f) + listOf(
                    parkedCar(415f, 260f, (PI / 2).toFloat(), 0xFFECEFF1),
                    parkedCar(635f, 260f, (PI / 2).toFloat(), 0xFF1565C0),
                    wall(525f, 160f, 520f, 26f),
                    cone(340f, 420f), cone(710f, 420f),
                    lamp(180f, 200f), lamp(870f, 200f)
                )
            )
        ),
        // Level 3: Parallel Park
        LevelDef(
            id = 3,
            title = "Paralel Park",
            subtitle = "İki araç arasına kusursuz gir",
            mode = GameMode.PARKING,
            difficulty = 2,
            rewardCash = 3400,
            worldWidth = 1150f,
            worldHeight = 900f,
            spawnX = 240f,
            spawnY = 520f,
            spawnAngle = 0f,
            parkingSpot = ParkingSpot(x = 640f, y = 340f, width = 68f, length = 132f, angle = 0f),
            obstacles = cloneObstacles(
                arenaWalls(1150f, 900f) + listOf(
                    curb(575f, 270f, 980f, 26f),
                    parkedCar(460f, 340f, 0f, 0xFF2E7D32),
                    parkedCar(820f, 340f, 0f, 0xFFC62828),
                    parkedCar(290f, 340f, 0f, 0xFF546E7A),
                    tree(240f, 190f), tree(580f, 190f), tree(900f, 190f),
                    lamp(380f, 240f), lamp(760f, 240f)
                )
            )
        ),
        // Level 4: L-Turn Corner Slot
        LevelDef(
            id = 4,
            title = "L Viraj Parkı",
            subtitle = "Dar köşeden dön ve park et",
            mode = GameMode.PARKING,
            difficulty = 2,
            rewardCash = 4000,
            worldWidth = 1200f,
            worldHeight = 1000f,
            spawnX = 260f,
            spawnY = 780f,
            spawnAngle = (-PI / 2).toFloat(),
            parkingSpot = ParkingSpot(x = 920f, y = 320f, width = 70f, length = 128f, angle = 0f),
            obstacles = cloneObstacles(
                arenaWalls(1200f, 1000f) + listOf(
                    building(640f, 620f, 440f, 220f, 0xFF263238),
                    wall(560f, 200f, 700f, 28f),
                    parkedCar(920f, 210f, 0f, 0xFFAD1457),
                    parkedCar(920f, 430f, 0f, 0xFF00838F),
                    cone(400f, 440f), cone(460f, 390f), cone(520f, 340f),
                    lamp(350f, 600f), lamp(950f, 600f)
                )
            )
        ),
        // Level 5: Slalom Cone Run
        LevelDef(
            id = 5,
            title = "Koni Slalom",
            subtitle = "Konilere çarpmadan sona ulaş",
            mode = GameMode.PARKING,
            difficulty = 2,
            rewardCash = 4600,
            worldWidth = 1150f,
            worldHeight = 1350f,
            spawnX = 575f,
            spawnY = 1180f,
            spawnAngle = (-PI / 2).toFloat(),
            parkingSpot = ParkingSpot(x = 575f, y = 210f, width = 72f, length = 130f, angle = (-PI / 2).toFloat()),
            obstacles = cloneObstacles(
                arenaWalls(1150f, 1350f) + listOf(
                    wall(220f, 680f, 140f, 880f),
                    wall(930f, 680f, 140f, 880f),
                    cone(460f, 960f), cone(575f, 820f), cone(690f, 680f),
                    cone(575f, 540f), cone(460f, 400f),
                    parkedCar(460f, 210f, (-PI / 2).toFloat(), 0xFFFFB300),
                    parkedCar(690f, 210f, (-PI / 2).toFloat(), 0xFF283593),
                    lamp(320f, 900f), lamp(830f, 500f)
                )
            )
        ),
        // Level 6: Diagonal Mall Bay
        LevelDef(
            id = 6,
            title = "AVM Çapraz Park",
            subtitle = "45 derece açıyla sıraya gir",
            mode = GameMode.PARKING,
            difficulty = 2,
            rewardCash = 5200,
            worldWidth = 1200f,
            worldHeight = 1000f,
            spawnX = 240f,
            spawnY = 740f,
            spawnAngle = 0f,
            parkingSpot = ParkingSpot(x = 740f, y = 370f, width = 68f, length = 128f, angle = (-PI / 4).toFloat()),
            obstacles = cloneObstacles(
                arenaWalls(1200f, 1000f) + listOf(
                    parkedCar(640f, 370f, (-PI / 4).toFloat(), 0xFF37474F),
                    parkedCar(840f, 370f, (-PI / 4).toFloat(), 0xFF6A1B9A),
                    parkedCar(540f, 370f, (-PI / 4).toFloat(), 0xFFEF6C00),
                    curb(700f, 200f, 700f, 28f),
                    building(280f, 340f, 200f, 320f, 0xFF1F2A3A),
                    lamp(480f, 650f), lamp(920f, 650f)
                )
            )
        ),
        // Level 7: Tight Garage Corridor
        LevelDef(
            id = 7,
            title = "Kapalı Otopark",
            subtitle = "Dar kolonlar arasından süzül",
            mode = GameMode.PARKING,
            difficulty = 2,
            rewardCash = 6000,
            worldWidth = 1350f,
            worldHeight = 1050f,
            spawnX = 180f,
            spawnY = 850f,
            spawnAngle = 0f,
            parkingSpot = ParkingSpot(x = 1130f, y = 260f, width = 68f, length = 126f, angle = (-PI / 2).toFloat()),
            obstacles = cloneObstacles(
                arenaWalls(1350f, 1050f) + listOf(
                    wall(520f, 690f, 740f, 44f),
                    wall(820f, 420f, 740f, 44f),
                    building(320f, 220f, 120f, 120f, 0xFF37474F),
                    building(640f, 220f, 120f, 120f, 0xFF37474F),
                    parkedCar(1010f, 260f, (-PI / 2).toFloat(), 0xFF00695C),
                    parkedCar(1250f, 260f, (-PI / 2).toFloat(), 0xFFD84315),
                    parkedCar(980f, 840f, 0f, 0xFF455A64),
                    cone(910f, 600f), cone(910f, 520f),
                    lamp(250f, 540f), lamp(1100f, 540f)
                )
            )
        ),
        // Level 8: Double Car Reverse Squeeze
        LevelDef(
            id = 8,
            title = "Usta Geri Park",
            subtitle = "Dar boşluğa geri vitesle gir",
            mode = GameMode.PARKING,
            difficulty = 3,
            rewardCash = 7500,
            worldWidth = 1200f,
            worldHeight = 1000f,
            spawnX = 320f,
            spawnY = 660f,
            spawnAngle = 0f,
            parkingSpot = ParkingSpot(x = 760f, y = 280f, width = 62f, length = 122f, angle = (PI / 2).toFloat()),
            obstacles = cloneObstacles(
                arenaWalls(1200f, 1000f) + listOf(
                    parkedCar(668f, 280f, (PI / 2).toFloat(), 0xFFB71C1C),
                    parkedCar(852f, 280f, (PI / 2).toFloat(), 0xFF1A237E),
                    parkedCar(540f, 520f, 0f, 0xFF2E7D32),
                    wall(760f, 160f, 440f, 24f),
                    cone(700f, 420f), cone(820f, 420f),
                    lamp(400f, 340f), lamp(1000f, 340f)
                )
            )
        ),
        // Level 9: VIP Alleyway
        LevelDef(
            id = 9,
            title = "VIP Sokak",
            subtitle = "Kör noktadan geç, paralel yanaş",
            mode = GameMode.PARKING,
            difficulty = 3,
            rewardCash = 9000,
            worldWidth = 1400f,
            worldHeight = 1050f,
            spawnX = 200f,
            spawnY = 230f,
            spawnAngle = 0f,
            parkingSpot = ParkingSpot(x = 1120f, y = 800f, width = 64f, length = 126f, angle = 0f),
            obstacles = cloneObstacles(
                arenaWalls(1400f, 1050f) + listOf(
                    building(480f, 540f, 420f, 260f, 0xFF212B3B),
                    building(920f, 440f, 260f, 420f, 0xFF212B3B),
                    parkedCar(960f, 800f, 0f, 0xFF00838F),
                    parkedCar(1280f, 800f, 0f, 0xFF8E24AA),
                    parkedCar(640f, 230f, 0f, 0xFF546E7A),
                    cone(1140f, 360f), cone(1180f, 520f),
                    tree(240f, 800f), tree(580f, 860f),
                    lamp(700f, 700f), lamp(1220f, 650f)
                )
            )
        ),
        // Level 10: Pro Final Gauntlet
        LevelDef(
            id = 10,
            title = "Şampiyonluk Parkı",
            subtitle = "Tüm engelleri aş, efsane ol",
            mode = GameMode.PARKING,
            difficulty = 3,
            rewardCash = 12500,
            worldWidth = 1500f,
            worldHeight = 1200f,
            spawnX = 210f,
            spawnY = 1020f,
            spawnAngle = (-PI / 2).toFloat(),
            parkingSpot = ParkingSpot(x = 1280f, y = 220f, width = 62f, length = 122f, angle = (-PI / 2).toFloat()),
            obstacles = cloneObstacles(
                arenaWalls(1500f, 1200f) + listOf(
                    wall(520f, 860f, 660f, 36f),
                    wall(980f, 620f, 660f, 36f),
                    building(320f, 400f, 220f, 300f, 0xFF1F2A3A),
                    building(680f, 260f, 140f, 140f, 0xFF37474F),
                    parkedCar(1186f, 220f, (-PI / 2).toFloat(), 0xFFD92638),
                    parkedCar(1374f, 220f, (-PI / 2).toFloat(), 0xFF00B86B),
                    parkedCar(1080f, 960f, 0f, 0xFF455A64),
                    cone(440f, 640f), cone(560f, 520f), cone(920f, 360f), cone(1120f, 420f),
                    lamp(250f, 680f), lamp(820f, 820f), lamp(1280f, 520f)
                )
            )
        )
    )

    fun buildFreeRoamCity(): LevelDef {
        val w = 4200f
        val h = 4200f
        val roads = listOf(
            // Horizontal arteries
            RoadStrip(w / 2f, 650f, w, 240f, horizontal = true, label = "Rumkale Yolu"),
            RoadStrip(w / 2f, 2100f, w, 280f, horizontal = true, label = "D850 Gaziantep - Adıyaman"),
            RoadStrip(w / 2f, 3550f, w, 230f, horizontal = true, label = "Fıstık Bahçeleri Yolu"),
            // Vertical arteries
            RoadStrip(650f, h / 2f, 230f, h, horizontal = false, label = "Karapınar Yolu"),
            RoadStrip(2100f, h / 2f, 270f, h, horizontal = false, label = "Hükümet Cd."),
            RoadStrip(3550f, h / 2f, 230f, h, horizontal = false, label = "Çarşı & Rumkale Cd.")
        )

        val waterZones = listOf(
            WaterZone(x = 3960f, y = 760f, width = 460f, height = 1480f, label = "Fırat Nehri"),
            WaterZone(x = 1120f, y = 1040f, width = 460f, height = 290f, label = "Karapınar Gölü")
        )

        val obstacles = mutableListOf<WorldObstacle>()
        obstacles.addAll(arenaWalls(w, h))

        // 1) Yavuzeli Saat Kulesi (iconic town square corner plaza!)
        obstacles += WorldObstacle(
            x = 1835f, y = 1835f, width = 74f, height = 74f,
            type = ObstacleType.BUILDING, colorHex = 0xFFD9C5A3, heightExtrude = 44f,
            landmarkKind = "CLOCK_TOWER"
        )

        // 2) NW Quadrant: Karapınar Gölü Parkı & Yavuzeli Merkez Cami
        obstacles += WorldObstacle(
            x = 1380f, y = 1460f, width = 230f, height = 190f,
            type = ObstacleType.BUILDING, colorHex = 0xFFE6DEC8, heightExtrude = 28f,
            landmarkKind = "MOSQUE"
        )
        obstacles += building(1720f, 1140f, 180f, 240f, 0xFF7D5D48, 22f)
        // Pine / plane trees around Karapınar Gölü
        for ((tx, ty) in listOf(
            870f to 880f, 940f to 1250f, 1120f to 1270f, 1340f to 1250f,
            1420f to 880f, 1480f to 1050f, 880f to 1100f
        )) {
            obstacles += tree(tx, ty)
        }

        // 3) NE Quadrant: Hükümet Konağı / Belediye & Rumkale (Fırat Nehri manzaralı!)
        obstacles += WorldObstacle(
            x = 2560f, y = 1480f, width = 340f, height = 220f,
            type = ObstacleType.BUILDING, colorHex = 0xFFC7B299, heightExtrude = 34f,
            landmarkKind = "GOV_HALL"
        )
        obstacles += building(2980f, 1460f, 260f, 220f, 0xFF5D4E42, 26f)
        obstacles += WorldObstacle(
            x = 3480f, y = 270f, width = 360f, height = 200f,
            type = ObstacleType.BUILDING, colorHex = 0xFF9E8262, heightExtrude = 46f,
            landmarkKind = "RUMKALE"
        )
        obstacles += building(2960f, 960f, 210f, 180f, 0xFF7B6754, 24f)
        obstacles += tree(2440f, 950f); obstacles += tree(2540f, 980f); obstacles += tree(2650f, 960f)
        obstacles += tree(3260f, 1150f); obstacles += tree(3290f, 1380f)
        obstacles += parkedCar(2460f, 1690f, 0f, 0xFFECEFF1)
        obstacles += parkedCar(2580f, 1690f, 0f, 0xFF3949AB)

        // 4) SW Quadrant: Yavuzeli İlçe Parkı, Drift Alanı & Antep Fıstığı Bahçeleri
        obstacles += building(960f, 2440f, 240f, 190f, 0xFF6B5344, 26f)
        obstacles += building(950f, 2760f, 220f, 170f, 0xFF514138, 22f)
        // Pistachio & olive groves (Fıstık / Zeytin Bahçeleri)
        for (fx in listOf(920f, 1080f, 1240f, 1400f, 1560f, 1720f)) {
            obstacles += tree(fx, 3180f)
            if (fx != 1240f && fx != 1400f) obstacles += tree(fx, 3340f)
        }
        // Plane trees in İlçe Parkı
        obstacles += tree(1740f, 2420f); obstacles += tree(1740f, 2560f); obstacles += tree(1740f, 2700f)
        // Playable drift cones in open square
        obstacles += cone(1320f, 2620f); obstacles += cone(1500f, 2620f)
        obstacles += cone(1320f, 2940f); obstacles += cone(1500f, 2940f)

        // 5) SE Quadrant: Fevzi Çakmak Mahallesi Çarşısı & Akaryakıt İstasyonu
        obstacles += building(2520f, 2460f, 280f, 210f, 0xFF8C6D53, 28f)
        obstacles += building(2980f, 2460f, 320f, 210f, 0xFF5E5048, 30f)
        obstacles += building(3060f, 3000f, 280f, 140f, 0xFF2B3A4A, 22f) // Fuel station canopy building
        obstacles += building(2520f, 3210f, 240f, 180f, 0xFF6B5C4E, 26f)
        obstacles += parkedCar(2460f, 2680f, (-PI / 2).toFloat(), 0xFFD92638)
        obstacles += parkedCar(2560f, 2680f, (-PI / 2).toFloat(), 0xFF0088EE)
        obstacles += parkedCar(2660f, 2680f, (-PI / 2).toFloat(), 0xFFFF6B1A)
        obstacles += tree(3280f, 3280f); obstacles += tree(2880f, 3280f)

        // Street lamps lining D850 Karayolu & Hükümet Caddesi
        for (p in listOf(960f, 1520f, 2420f, 2980f)) {
            obstacles += lamp(p, 1935f)
            obstacles += lamp(p, 2265f)
            obstacles += lamp(1935f, p)
            obstacles += lamp(2265f, p)
        }
        // Scenic lamps along Rumkale road
        for (p in listOf(1200f, 2000f, 2800f, 3400f)) {
            obstacles += lamp(p, 510f)
        }

        // AI Traffic loops across Yavuzeli arteries
        val loopD850 = listOf(
            TrafficWaypoint(710f, 2170f),
            TrafficWaypoint(3490f, 2170f),
            TrafficWaypoint(3490f, 700f),
            TrafficWaypoint(710f, 700f)
        )
        val loopSouth = listOf(
            TrafficWaypoint(3490f, 2030f),
            TrafficWaypoint(710f, 2030f),
            TrafficWaypoint(710f, 3500f),
            TrafficWaypoint(3490f, 3500f)
        )
        val loopHukumet = listOf(
            TrafficWaypoint(2165f, 650f),
            TrafficWaypoint(2165f, 3550f),
            TrafficWaypoint(2035f, 3550f),
            TrafficWaypoint(2035f, 650f)
        )

        val traffic = listOf(
            TrafficCar(1180f, 2170f, 0f, 170f, 185f, 0xFFECEFF1, loopD850, 1, driverSkill = DriverSkill.GOOD),
            TrafficCar(2780f, 2170f, 0f, 210f, 235f, 0xFF1E88E5, loopD850, 1, driverSkill = DriverSkill.BAD, swervePhase = 1.2f),
            TrafficCar(3490f, 1300f, (-PI / 2).toFloat(), 165f, 180f, 0xFF43A047, loopD850, 2, driverSkill = DriverSkill.GOOD),
            TrafficCar(1760f, 700f, PI.toFloat(), 195f, 225f, 0xFFFFB300, loopD850, 3, driverSkill = DriverSkill.BAD, swervePhase = 2.4f),
            TrafficCar(2500f, 2030f, PI.toFloat(), 175f, 190f, 0xFFE53935, loopSouth, 1, driverSkill = DriverSkill.NORMAL),
            TrafficCar(1350f, 3500f, 0f, 200f, 240f, 0xFF8E24AA, loopSouth, 3, driverSkill = DriverSkill.BAD, swervePhase = 0.7f),
            TrafficCar(2165f, 1480f, (PI / 2).toFloat(), 170f, 180f, 0xFF546E7A, loopHukumet, 1, driverSkill = DriverSkill.GOOD),
            TrafficCar(2035f, 2820f, (-PI / 2).toFloat(), 205f, 235f, 0xFFFF7043, loopHukumet, 3, driverSkill = DriverSkill.BAD, swervePhase = 3.1f),
            TrafficCar(3490f, 2750f, (PI / 2).toFloat(), 160f, 172f, 0xFFCFD8DC, loopSouth, 3, driverSkill = DriverSkill.GOOD),
            TrafficCar(710f, 1420f, (PI / 2).toFloat(), 165f, 180f, 0xFF26A69A, loopD850, 0, driverSkill = DriverSkill.NORMAL)
        )

        val speedTraps = listOf(
            SpeedTrap(1480f, 2100f, 38f, 260f, "D850 RADAR"),
            SpeedTrap(2820f, 2100f, 38f, 260f, "D850 RADAR"),
            SpeedTrap(2100f, 1320f, 250f, 38f, "HÜKÜMET RADAR"),
            SpeedTrap(2880f, 650f, 38f, 220f, "RUMKALE RADAR")
        )

        val fuelZones = listOf(
            FuelZone(2820f, 3000f, 105f)
        )

        val driftZones = listOf(
            DriftClipZone(1410f, 2780f, 140f, "DRİFT MEYDANI"),
            DriftClipZone(2100f, 2100f, 155f, "YAVUZELİ KAVŞAK")
        )

        val surfaceBays = listOf(
            ParkingSpot(2460f, 2810f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2560f, 2810f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2660f, 2810f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2460f, 1790f, 68f, 126f, 0f)
        )

        val npcs = listOf(
            // Yavuzeli Meydanı & Hükümet Caddesi pedestrians
            PedestrianNpc(1920f, 1920f, 0f, 38f, 0xFFE53935, 0xFF1E293B, path = listOf(TrafficWaypoint(1920f, 1920f), TrafficWaypoint(1180f, 1920f))),
            PedestrianNpc(2280f, 1920f, 0f, 34f, 0xFF1E88E5, 0xFF263238, path = listOf(TrafficWaypoint(2280f, 1920f), TrafficWaypoint(3020f, 1920f))),
            PedestrianNpc(1920f, 2280f, 0f, 40f, 0xFF43A047, 0xFF37474F, path = listOf(TrafficWaypoint(1920f, 2280f), TrafficWaypoint(1160f, 2280f))),
            PedestrianNpc(2280f, 2280f, 0f, 36f, 0xFFFDD835, 0xFF1C2430, path = listOf(TrafficWaypoint(2280f, 2280f), TrafficWaypoint(3060f, 2280f))),
            // Hükümet Konağı / Cami sidewalks
            PedestrianNpc(1920f, 1480f, 0f, 33f, 0xFFAB47BC, 0xFF263238, path = listOf(TrafficWaypoint(1920f, 920f), TrafficWaypoint(1920f, 1800f))),
            PedestrianNpc(2280f, 1180f, 0f, 37f, 0xFFFF7043, 0xFF3E2723, path = listOf(TrafficWaypoint(2280f, 1800f), TrafficWaypoint(2280f, 940f))),
            // İlçe Parkı & Çarşı
            PedestrianNpc(1920f, 2600f, 0f, 35f, 0xFF26A69A, 0xFF1E293B, path = listOf(TrafficWaypoint(1920f, 2360f), TrafficWaypoint(1920f, 3150f))),
            PedestrianNpc(2280f, 2860f, 0f, 39f, 0xFFEC407A, 0xFF283593, path = listOf(TrafficWaypoint(2280f, 3150f), TrafficWaypoint(2280f, 2360f))),
            // Rumkale lookout tourists
            PedestrianNpc(3360f, 520f, 0f, 28f, 0xFFECEFF1, 0xFF37474F, path = listOf(TrafficWaypoint(3240f, 490f), TrafficWaypoint(3660f, 490f))),
            PedestrianNpc(3620f, 820f, 0f, 30f, 0xFF00D4FF, 0xFF263238, path = listOf(TrafficWaypoint(3710f, 780f), TrafficWaypoint(3710f, 1280f))),
            // Karapınar Gölü walkers
            PedestrianNpc(1180f, 1320f, 0f, 32f, 0xFF5C6BC0, 0xFF1A237E, path = listOf(TrafficWaypoint(900f, 1320f), TrafficWaypoint(1360f, 1320f))),
            // Fıstık Bahçesi
            PedestrianNpc(1540f, 3380f, 0f, 30f, 0xFFFFB300, 0xFF3E2723, path = listOf(TrafficWaypoint(1100f, 3400f), TrafficWaypoint(1800f, 3400f)))
        )

        val landmarks = listOf(
            MapLandmark("Yavuzeli Meydanı", 2100f, 2100f, 2100f, 2360f, (-PI / 2).toFloat(), 0xFFFF6B1A),
            MapLandmark("Rumkale & Fırat", 3520f, 420f, 3400f, 650f, 0f, 0xFF00D4FF),
            MapLandmark("Hükümet Konağı", 2560f, 1480f, 2165f, 1520f, 0f, 0xFFFFC400),
            MapLandmark("Merkez Cami", 1380f, 1460f, 1980f, 1480f, PI.toFloat(), 0xFFE6DEC8),
            MapLandmark("Karapınar Gölü", 1120f, 1040f, 1120f, 650f, (PI / 2).toFloat(), 0xFF29B6F6),
            MapLandmark("İlçe Parkı", 1740f, 2560f, 2035f, 2560f, PI.toFloat(), 0xFF00E676),
            MapLandmark("Drift Meydanı", 1410f, 2780f, 1410f, 2780f, 0f, 0xFFFF5252),
            MapLandmark("Fevzi Çakmak Çarşı", 2750f, 2460f, 2750f, 2170f, (PI / 2).toFloat(), 0xFFD4AF37),
            MapLandmark("Akaryakıt / NOS", 2820f, 3000f, 2820f, 3000f, 0f, 0xFF00E676),
            MapLandmark("Fıstık Bahçeleri", 1320f, 3260f, 1320f, 3500f, (-PI / 2).toFloat(), 0xFF76FF03)
        )

        return LevelDef(
            id = 100,
            title = "Yavuzeli Haritası",
            subtitle = "Gaziantep • Rumkale, Meydan & D850",
            mode = GameMode.FREE_ROAM,
            difficulty = 1,
            rewardCash = 0,
            worldWidth = w,
            worldHeight = h,
            spawnX = 2100f,
            spawnY = 2360f,
            spawnAngle = (-PI / 2).toFloat(),
            roads = roads,
            obstacles = cloneObstacles(obstacles),
            trafficCars = traffic,
            npcs = npcs,
            speedTraps = speedTraps,
            fuelZones = fuelZones,
            driftZones = driftZones,
            surfaceLines = surfaceBays,
            waterZones = waterZones,
            landmarks = landmarks
        )
    }

    /** Gaziantep Merkez Haritası: Gaziantep Kalesi, Alleben Göleti, Stadyum, İpekyolu & Bakırcılar Çarşısı */
    fun buildGaziantepCity(): LevelDef {
        val w = 4600f
        val h = 4600f
        val roads = listOf(
            // Wide Gaziantep boulevards
            RoadStrip(w / 2f, 720f, w, 290f, horizontal = true, label = "İpekyolu (D400)"),
            RoadStrip(w / 2f, 2300f, w, 300f, horizontal = true, label = "Atatürk Bulvarı"),
            RoadStrip(w / 2f, 3880f, w, 250f, horizontal = true, label = "Üniversite Bulvarı"),
            // Vertical avenues
            RoadStrip(720f, h / 2f, 260f, h, horizontal = false, label = "Kavaklık Cd."),
            RoadStrip(2300f, h / 2f, 290f, h, horizontal = false, label = "Demokrasi Cd."),
            RoadStrip(3880f, h / 2f, 260f, h, horizontal = false, label = "Sanko - Kale Cd.")
        )

        val waterZones = listOf(
            WaterZone(x = 1280f, y = 1320f, width = 620f, height = 430f, label = "Alleben Göleti")
        )

        val obstacles = mutableListOf<WorldObstacle>()
        obstacles.addAll(arenaWalls(w, h))

        // Iconic Gaziantep Kalesi (hilltop stone citadel near center-NE!)
        obstacles += WorldObstacle(
            x = 2920f, y = 1660f, width = 340f, height = 270f,
            type = ObstacleType.BUILDING, colorHex = 0xFFB89E7A, heightExtrude = 48f,
            landmarkKind = "GAZIANTEP_CASTLE"
        )
        // Gaziantep Stadyumu (modern red/dark arena!)
        obstacles += WorldObstacle(
            x = 3260f, y = 3200f, width = 420f, height = 290f,
            type = ObstacleType.BUILDING, colorHex = 0xFF2B2D38, heightExtrude = 34f,
            landmarkKind = "STADIUM"
        )
        // Historic Mosque near Bakırcılar Çarşısı
        obstacles += WorldObstacle(
            x = 2660f, y = 2720f, width = 240f, height = 200f,
            type = ObstacleType.BUILDING, colorHex = 0xFFE6DEC8, heightExtrude = 30f,
            landmarkKind = "MOSQUE"
        )
        // Sanko Park Mall & Downtown Towers
        obstacles += building(3480f, 1280f, 340f, 230f, 0xFF2E435A, 42f)
        obstacles += building(3460f, 1680f, 260f, 240f, 0xFF3A4E66, 36f)
        obstacles += building(2660f, 1180f, 280f, 220f, 0xFF4F5D73, 40f)
        obstacles += building(1900f, 1180f, 220f, 240f, 0xFF3C4959, 44f)
        obstacles += building(3160f, 2720f, 260f, 200f, 0xFF7D5D48, 28f) // Bakırcılar Çarşısı
        obstacles += building(3480f, 2700f, 220f, 200f, 0xFF8C6D53, 26f)
        obstacles += building(2660f, 3420f, 260f, 180f, 0xFF2B3A4A, 22f) // Fuel station canopy
        obstacles += building(1080f, 2760f, 240f, 220f, 0xFF6B5344, 30f)
        obstacles += building(1080f, 3140f, 230f, 200f, 0xFF534138, 26f)
        obstacles += building(1820f, 3460f, 260f, 180f, 0xFF334155, 32f)

        // Clock / Monument plaza near Demokrasi Meydanı
        obstacles += WorldObstacle(
            x = 2010f, y = 2010f, width = 76f, height = 76f,
            type = ObstacleType.BUILDING, colorHex = 0xFFD9C5A3, heightExtrude = 46f,
            landmarkKind = "CLOCK_TOWER"
        )

        // Lush trees around Alleben Göleti & Masal / Kavaklık Parkı
        for ((tx, ty) in listOf(
            930f to 1080f, 1120f to 1030f, 1340f to 1030f, 1560f to 1060f,
            930f to 1590f, 1140f to 1610f, 1360f to 1620f, 1580f to 1600f,
            1880f to 2620f, 1880f to 2780f, 1880f to 2940f, 1740f to 2700f,
            1740f to 2880f, 1600f to 2640f, 1480f to 3480f, 1320f to 3480f
        )) {
            obstacles += tree(tx, ty)
        }

        // Parked cars near Çarşı & Sanko Park
        obstacles += parkedCar(3340f, 1940f, 0f, 0xFFD92638)
        obstacles += parkedCar(3460f, 1940f, 0f, 0xFF0088EE)
        obstacles += parkedCar(2880f, 2900f, (-PI / 2).toFloat(), 0xFFECEFF1)
        obstacles += parkedCar(2980f, 2900f, (-PI / 2).toFloat(), 0xFFFF6B1A)

        // Drift cones at Demokrasi / Masal drift pad
        obstacles += cone(1440f, 2820f); obstacles += cone(1620f, 2820f)
        obstacles += cone(1440f, 3060f); obstacles += cone(1620f, 3060f)

        // Avenue street lamps
        for (p in listOf(1080f, 1680f, 2680f, 3280f)) {
            obstacles += lamp(p, 2125f)
            obstacles += lamp(p, 2475f)
            obstacles += lamp(2125f, p)
            obstacles += lamp(2475f, p)
        }
        for (p in listOf(1200f, 2000f, 2800f, 3500f)) {
            obstacles += lamp(p, 550f)
        }

        // Traffic loops with GOOD / NORMAL / BAD driver mix!
        val loopIpek = listOf(
            TrafficWaypoint(780f, 2380f),
            TrafficWaypoint(3820f, 2380f),
            TrafficWaypoint(3820f, 770f),
            TrafficWaypoint(780f, 770f)
        )
        val loopUni = listOf(
            TrafficWaypoint(3820f, 2220f),
            TrafficWaypoint(780f, 2220f),
            TrafficWaypoint(780f, 3820f),
            TrafficWaypoint(3820f, 3820f)
        )
        val loopDemo = listOf(
            TrafficWaypoint(2370f, 720f),
            TrafficWaypoint(2370f, 3880f),
            TrafficWaypoint(2230f, 3880f),
            TrafficWaypoint(2230f, 720f)
        )

        val traffic = listOf(
            TrafficCar(1250f, 2380f, 0f, 180f, 195f, 0xFFECEFF1, loopIpek, 1, driverSkill = DriverSkill.GOOD),
            TrafficCar(2950f, 2380f, 0f, 230f, 260f, 0xFFE53935, loopIpek, 1, driverSkill = DriverSkill.BAD, swervePhase = 0.8f),
            TrafficCar(3820f, 1520f, (-PI / 2).toFloat(), 170f, 185f, 0xFF43A047, loopIpek, 2, driverSkill = DriverSkill.GOOD),
            TrafficCar(2100f, 770f, PI.toFloat(), 240f, 270f, 0xFFFFB300, loopIpek, 3, driverSkill = DriverSkill.BAD, swervePhase = 2.1f),
            TrafficCar(1450f, 770f, PI.toFloat(), 185f, 200f, 0xFF1E88E5, loopIpek, 3, driverSkill = DriverSkill.NORMAL),
            TrafficCar(2780f, 2220f, PI.toFloat(), 220f, 250f, 0xFF8E24AA, loopUni, 1, driverSkill = DriverSkill.BAD, swervePhase = 1.6f),
            TrafficCar(1420f, 3820f, 0f, 175f, 190f, 0xFF546E7A, loopUni, 3, driverSkill = DriverSkill.GOOD),
            TrafficCar(2370f, 1620f, (PI / 2).toFloat(), 210f, 240f, 0xFFFF7043, loopDemo, 1, driverSkill = DriverSkill.BAD, swervePhase = 3.5f),
            TrafficCar(2230f, 3100f, (-PI / 2).toFloat(), 165f, 180f, 0xFFCFD8DC, loopDemo, 3, driverSkill = DriverSkill.GOOD),
            TrafficCar(3820f, 3050f, (PI / 2).toFloat(), 180f, 195f, 0xFF26A69A, loopUni, 3, driverSkill = DriverSkill.NORMAL),
            TrafficCar(780f, 1580f, (PI / 2).toFloat(), 220f, 245f, 0xFFD81B60, loopIpek, 0, driverSkill = DriverSkill.BAD, swervePhase = 4.2f),
            TrafficCar(2850f, 3820f, 0f, 170f, 182f, 0xFF7CB342, loopUni, 3, driverSkill = DriverSkill.GOOD)
        )

        val speedTraps = listOf(
            SpeedTrap(1760f, 720f, 38f, 270f, "İPEKYOLU RADAR"),
            SpeedTrap(3120f, 720f, 38f, 270f, "İPEKYOLU RADAR"),
            SpeedTrap(1680f, 2300f, 38f, 280f, "ATATÜRK RADAR"),
            SpeedTrap(2300f, 3180f, 270f, 38f, "DEMOKRASİ RADAR")
        )

        val fuelZones = listOf(
            FuelZone(2660f, 3260f, 110f)
        )

        val driftZones = listOf(
            DriftClipZone(1530f, 2940f, 145f, "MASAL DRİFT"),
            DriftClipZone(2300f, 2300f, 165f, "DEMOKRASİ MEYDANI")
        )

        val surfaceBays = listOf(
            ParkingSpot(3340f, 2050f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(3460f, 2050f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2880f, 3020f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2980f, 3020f, 68f, 126f, (-PI / 2).toFloat())
        )

        val npcs = listOf(
            PedestrianNpc(2100f, 2110f, 0f, 38f, 0xFFE53935, 0xFF1E293B, path = listOf(TrafficWaypoint(2100f, 2110f), TrafficWaypoint(1320f, 2110f))),
            PedestrianNpc(2500f, 2110f, 0f, 36f, 0xFF1E88E5, 0xFF263238, path = listOf(TrafficWaypoint(2500f, 2110f), TrafficWaypoint(3380f, 2110f))),
            PedestrianNpc(2100f, 2490f, 0f, 40f, 0xFF43A047, 0xFF37474F, path = listOf(TrafficWaypoint(2100f, 2490f), TrafficWaypoint(1340f, 2490f))),
            PedestrianNpc(2500f, 2490f, 0f, 35f, 0xFFFDD835, 0xFF1C2430, path = listOf(TrafficWaypoint(2500f, 2490f), TrafficWaypoint(3380f, 2490f))),
            PedestrianNpc(2110f, 1620f, 0f, 34f, 0xFFAB47BC, 0xFF263238, path = listOf(TrafficWaypoint(2110f, 1020f), TrafficWaypoint(2110f, 1940f))),
            PedestrianNpc(2490f, 1340f, 0f, 38f, 0xFFFF7043, 0xFF3E2723, path = listOf(TrafficWaypoint(2490f, 1940f), TrafficWaypoint(2490f, 1020f))),
            PedestrianNpc(2110f, 2860f, 0f, 36f, 0xFF26A69A, 0xFF1E293B, path = listOf(TrafficWaypoint(2110f, 2560f), TrafficWaypoint(2110f, 3420f))),
            PedestrianNpc(2490f, 3140f, 0f, 37f, 0xFFEC407A, 0xFF283593, path = listOf(TrafficWaypoint(2490f, 3420f), TrafficWaypoint(2490f, 2560f))),
            PedestrianNpc(1180f, 1660f, 0f, 30f, 0xFFECEFF1, 0xFF37474F, path = listOf(TrafficWaypoint(960f, 1660f), TrafficWaypoint(1560f, 1660f))),
            PedestrianNpc(3060f, 1880f, 0f, 33f, 0xFF00D4FF, 0xFF263238, path = listOf(TrafficWaypoint(2800f, 1880f), TrafficWaypoint(3320f, 1880f))),
            PedestrianNpc(3260f, 3420f, 0f, 35f, 0xFFE53935, 0xFF1E293B, path = listOf(TrafficWaypoint(3020f, 3420f), TrafficWaypoint(3500f, 3420f))),
            PedestrianNpc(1580f, 3460f, 0f, 31f, 0xFFFFB300, 0xFF3E2723, path = listOf(TrafficWaypoint(1320f, 3460f), TrafficWaypoint(1740f, 3460f)))
        )

        val landmarks = listOf(
            MapLandmark("Demokrasi Meydanı", 2300f, 2300f, 2300f, 2580f, (-PI / 2).toFloat(), 0xFFFF6B1A),
            MapLandmark("Gaziantep Kalesi", 2920f, 1660f, 2920f, 2220f, (-PI / 2).toFloat(), 0xFFD7A86E),
            MapLandmark("Alleben Göleti", 1280f, 1320f, 1280f, 720f, (PI / 2).toFloat(), 0xFF29B6F6),
            MapLandmark("Gaziantep Stadyumu", 3260f, 3200f, 3260f, 3820f, (-PI / 2).toFloat(), 0xFFE53935),
            MapLandmark("Bakırcılar Çarşısı", 3160f, 2720f, 3160f, 2380f, (PI / 2).toFloat(), 0xFFD4AF37),
            MapLandmark("Merkez Cami", 2660f, 2720f, 2370f, 2720f, 0f, 0xFFE6DEC8),
            MapLandmark("Masal Parkı", 1740f, 2780f, 2230f, 2780f, PI.toFloat(), 0xFF00E676),
            MapLandmark("Masal Drift Alanı", 1530f, 2940f, 1530f, 2940f, 0f, 0xFFFF5252),
            MapLandmark("Akaryakıt / NOS", 2660f, 3260f, 2660f, 3260f, 0f, 0xFF00E676),
            MapLandmark("İpekyolu (D400)", 2300f, 720f, 1980f, 720f, 0f, 0xFF00D4FF)
        )

        return LevelDef(
            id = 101,
            title = "Gaziantep Merkez",
            subtitle = "Kale, Alleben Göleti, Stadyum & İpekyolu",
            mode = GameMode.FREE_ROAM,
            difficulty = 1,
            rewardCash = 0,
            worldWidth = w,
            worldHeight = h,
            spawnX = 2300f,
            spawnY = 2580f,
            spawnAngle = (-PI / 2).toFloat(),
            roads = roads,
            obstacles = cloneObstacles(obstacles),
            trafficCars = traffic,
            npcs = npcs,
            speedTraps = speedTraps,
            fuelZones = fuelZones,
            driftZones = driftZones,
            surfaceLines = surfaceBays,
            waterZones = waterZones,
            landmarks = landmarks
        )
    }

    fun buildDriftArena(): LevelDef {
        val w = 2400f
        val h = 1900f
        val obstacles = arenaWalls(w, h) + listOf(
            building(1200f, 950f, 480f, 340f, 0xFF1F2A3A, 32f),
            curb(620f, 520f, 180f, 180f),
            curb(1780f, 520f, 180f, 180f),
            curb(620f, 1380f, 180f, 180f),
            curb(1780f, 1380f, 180f, 180f),
            cone(1200f, 420f), cone(1200f, 1480f),
            cone(520f, 950f), cone(1880f, 950f),
            lamp(350f, 350f), lamp(2050f, 350f),
            lamp(350f, 1550f), lamp(2050f, 1550f),
            lamp(1200f, 220f), lamp(1200f, 1680f)
        )

        val driftZones = listOf(
            DriftClipZone(1200f, 430f, 150f, "x2 BÖLGE"),
            DriftClipZone(1200f, 1470f, 150f, "x2 BÖLGE"),
            DriftClipZone(440f, 950f, 140f, "x3 APEX"),
            DriftClipZone(1960f, 950f, 140f, "x3 APEX")
        )

        val spectators = listOf(
            PedestrianNpc(1040f, 120f, (PI / 2).toFloat(), 0f, 0xFFE53935, 0xFF1E293B, path = emptyList()),
            PedestrianNpc(1120f, 120f, (PI / 2).toFloat(), 0f, 0xFF00D4FF, 0xFF263238, path = emptyList()),
            PedestrianNpc(1240f, 120f, (PI / 2).toFloat(), 0f, 0xFFFFB300, 0xFF1E293B, path = emptyList()),
            PedestrianNpc(1320f, 120f, (PI / 2).toFloat(), 0f, 0xFF43A047, 0xFF212121, path = emptyList()),
            PedestrianNpc(1080f, 1780f, (-PI / 2).toFloat(), 0f, 0xFFAB47BC, 0xFF263238, path = emptyList()),
            PedestrianNpc(1180f, 1780f, (-PI / 2).toFloat(), 0f, 0xFFFF6B1A, 0xFF1C2430, path = emptyList()),
            PedestrianNpc(1290f, 1780f, (-PI / 2).toFloat(), 0f, 0xFFECEFF1, 0xFF37474F, path = emptyList())
        )

        return LevelDef(
            id = 200,
            title = "Drift Arenası",
            subtitle = "90 saniyede en yüksek drift skorunu yap",
            mode = GameMode.DRIFT_ARENA,
            difficulty = 2,
            rewardCash = 0,
            worldWidth = w,
            worldHeight = h,
            spawnX = 1200f,
            spawnY = 1600f,
            spawnAngle = 0f,
            obstacles = cloneObstacles(obstacles),
            npcs = spectators,
            driftZones = driftZones
        )
    }

    private fun arenaWalls(w: Float, h: Float): List<WorldObstacle> {
        val t = 44f
        return listOf(
            WorldObstacle(w / 2f, t / 2f, w, t, 0f, ObstacleType.WALL, 0xFF334155, heightExtrude = 18f),
            WorldObstacle(w / 2f, h - t / 2f, w, t, 0f, ObstacleType.WALL, 0xFF334155, heightExtrude = 18f),
            WorldObstacle(t / 2f, h / 2f, t, h, 0f, ObstacleType.WALL, 0xFF334155, heightExtrude = 18f),
            WorldObstacle(w - t / 2f, h / 2f, t, h, 0f, ObstacleType.WALL, 0xFF334155, heightExtrude = 18f)
        )
    }

    private fun wall(x: Float, y: Float, w: Float, h: Float) =
        WorldObstacle(x, y, w, h, 0f, ObstacleType.WALL, 0xFF3B4759, heightExtrude = 16f)

    private fun curb(x: Float, y: Float, w: Float, h: Float) =
        WorldObstacle(x, y, w, h, 0f, ObstacleType.CURB, 0xFF4F5D73, heightExtrude = 8f)

    private fun building(x: Float, y: Float, w: Float, h: Float, color: Long, extrude: Float = 32f) =
        WorldObstacle(x, y, w, h, 0f, ObstacleType.BUILDING, color, heightExtrude = extrude)

    private fun parkedCar(x: Float, y: Float, angle: Float, color: Long) =
        WorldObstacle(x, y, 88f, 44f, angle, ObstacleType.PARKED_CAR, color, heightExtrude = 10f)

    private fun cone(x: Float, y: Float) =
        WorldObstacle(x, y, 16f, 16f, 0f, ObstacleType.CONE, 0xFFFF6D00, isDynamicCone = true, heightExtrude = 6f)

    private fun tree(x: Float, y: Float) =
        WorldObstacle(x, y, 36f, 36f, 0f, ObstacleType.TREE, 0xFF2E7D32, heightExtrude = 14f)

    private fun lamp(x: Float, y: Float) =
        WorldObstacle(x, y, 12f, 12f, 0f, ObstacleType.LAMP_POST, 0xFFFFE082, heightExtrude = 24f)
}
