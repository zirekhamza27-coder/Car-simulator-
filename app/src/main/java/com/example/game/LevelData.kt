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
    val heightExtrude: Float = 26f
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
    val hasCrosswalkEnd: Boolean = false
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
    var braking: Boolean = false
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
    val speedTraps: List<SpeedTrap> = emptyList(),
    val fuelZones: List<FuelZone> = emptyList(),
    val driftZones: List<DriftClipZone> = emptyList(),
    val surfaceLines: List<ParkingSpot> = emptyList() // painted empty bays for realism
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
        val w = 3600f
        val h = 3600f
        val roads = listOf(
            // Horizontal boulevards
            RoadStrip(w / 2f, 500f, w, 240f, horizontal = true),
            RoadStrip(w / 2f, 1800f, w, 260f, horizontal = true),
            RoadStrip(w / 2f, 3100f, w, 240f, horizontal = true),
            // Vertical boulevards
            RoadStrip(500f, h / 2f, 240f, h, horizontal = false),
            RoadStrip(1800f, h / 2f, 260f, h, horizontal = false),
            RoadStrip(3100f, h / 2f, 240f, h, horizontal = false)
        )

        val obstacles = mutableListOf<WorldObstacle>()
        obstacles.addAll(arenaWalls(w, h))

        // City blocks with varied 2.5D buildings & trees
        val blockCenters = listOf(
            1150f to 1150f,
            2450f to 1150f,
            1150f to 2450f,
            2450f to 2450f
        )
        blockCenters.forEachIndexed { idx, (bx, by) ->
            when (idx) {
                0 -> {
                    // Downtown Skyscrapers
                    obstacles += building(bx - 160f, by - 140f, 320f, 280f, 0xFF1E293B, 46f)
                    obstacles += building(bx + 200f, by - 140f, 260f, 280f, 0xFF283548, 38f)
                    obstacles += building(bx - 140f, by + 200f, 360f, 240f, 0xFF243041, 34f)
                    obstacles += tree(bx + 210f, by + 180f)
                    obstacles += tree(bx + 270f, by + 250f)
                }
                1 -> {
                    // Open Parking Plaza & Cafe
                    obstacles += building(bx + 180f, by - 200f, 360f, 220f, 0xFF2E3B4E, 30f)
                    obstacles += parkedCar(bx - 190f, by - 150f, (-PI / 2).toFloat(), 0xFFD92638)
                    obstacles += parkedCar(bx - 90f, by - 150f, (-PI / 2).toFloat(), 0xFF0088EE)
                    obstacles += parkedCar(bx + 10f, by + 220f, (PI / 2).toFloat(), 0xFFFF6B1A)
                    obstacles += tree(bx - 280f, by + 240f)
                    obstacles += tree(bx + 280f, by + 240f)
                }
                2 -> {
                    // Drift Cone Playground!
                    obstacles += building(bx - 240f, by - 220f, 240f, 240f, 0xFF273447, 28f)
                    obstacles += cone(bx + 40f, by - 60f)
                    obstacles += cone(bx + 180f, by + 40f)
                    obstacles += cone(bx - 40f, by + 160f)
                    obstacles += cone(bx + 160f, by + 200f)
                    obstacles += tree(bx + 290f, by - 240f)
                }
                else -> {
                    // Gas Station & Tuning Yard
                    obstacles += building(bx, by - 220f, 420f, 160f, 0xFF334155, 24f)
                    obstacles += building(bx - 220f, by + 200f, 240f, 240f, 0xFF253244, 30f)
                    obstacles += tree(bx + 260f, by + 220f)
                    obstacles += tree(bx + 160f, by + 270f)
                }
            }
        }

        // Street lamps lining main boulevards
        for (p in listOf(780f, 1480f, 2120f, 2820f)) {
            obstacles += lamp(p, 1645f)
            obstacles += lamp(p, 1955f)
            obstacles += lamp(1645f, p)
            obstacles += lamp(1955f, p)
        }

        // AI Traffic loops
        val loop1 = listOf(
            TrafficWaypoint(550f, 1850f),
            TrafficWaypoint(3050f, 1850f),
            TrafficWaypoint(3050f, 550f),
            TrafficWaypoint(550f, 550f)
        )
        val loop2 = listOf(
            TrafficWaypoint(3050f, 1750f),
            TrafficWaypoint(550f, 1750f),
            TrafficWaypoint(550f, 3050f),
            TrafficWaypoint(3050f, 3050f)
        )
        val loop3 = listOf(
            TrafficWaypoint(1855f, 500f),
            TrafficWaypoint(1855f, 3100f),
            TrafficWaypoint(1745f, 3100f),
            TrafficWaypoint(1745f, 500f)
        )

        val traffic = listOf(
            TrafficCar(1100f, 1850f, 0f, 170f, 180f, 0xFFECEFF1, loop1, 1),
            TrafficCar(2400f, 1850f, 0f, 155f, 170f, 0xFF1E88E5, loop1, 1),
            TrafficCar(3050f, 1100f, (-PI / 2).toFloat(), 165f, 180f, 0xFF43A047, loop1, 2),
            TrafficCar(1500f, 550f, PI.toFloat(), 160f, 175f, 0xFFFFB300, loop1, 3),
            TrafficCar(2200f, 1750f, PI.toFloat(), 175f, 185f, 0xFFE53935, loop2, 1),
            TrafficCar(1100f, 3050f, 0f, 170f, 180f, 0xFF8E24AA, loop2, 3),
            TrafficCar(1855f, 1300f, (PI / 2).toFloat(), 180f, 190f, 0xFF546E7A, loop3, 1),
            TrafficCar(1745f, 2500f, (-PI / 2).toFloat(), 180f, 190f, 0xFFFF7043, loop3, 3)
        )

        val speedTraps = listOf(
            SpeedTrap(1400f, 1800f, 38f, 240f, "RADAR"),
            SpeedTrap(1800f, 1150f, 240f, 38f, "RADAR"),
            SpeedTrap(2500f, 500f, 38f, 220f, "RADAR")
        )

        val fuelZones = listOf(
            FuelZone(2450f, 2480f, 95f)
        )

        val driftZones = listOf(
            DriftClipZone(1240f, 2500f, 130f, "DRİFT ALANI"),
            DriftClipZone(1800f, 1800f, 150f, "KAVŞAK DRİFT")
        )

        val surfaceBays = listOf(
            ParkingSpot(2260f, 2300f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2360f, 2300f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2460f, 2300f, 68f, 126f, (-PI / 2).toFloat()),
            ParkingSpot(2560f, 2300f, 68f, 126f, (-PI / 2).toFloat())
        )

        return LevelDef(
            id = 100,
            title = "Serbest Sürüş",
            subtitle = "Şehirde gez, drift at, egzoz patlat",
            mode = GameMode.FREE_ROAM,
            difficulty = 1,
            rewardCash = 0,
            worldWidth = w,
            worldHeight = h,
            spawnX = 1800f,
            spawnY = 2050f,
            spawnAngle = (-PI / 2).toFloat(),
            roads = roads,
            obstacles = cloneObstacles(obstacles),
            trafficCars = traffic,
            speedTraps = speedTraps,
            fuelZones = fuelZones,
            driftZones = driftZones,
            surfaceLines = surfaceBays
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
