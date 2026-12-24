package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.CameraViewMode
import com.example.data.CarBodyStyle
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.GraphicsQuality
import com.example.data.PaintFinish
import com.example.data.RimStyle
import com.example.data.SpoilerType
import com.example.data.TimeOfDay
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, zero-dependency, crash-proof real-time 3D perspective engine
 * rendered via Compose Canvas with near-plane clipping, depth sorting,
 * directional lighting, sky dome, distance fog, 3D multi-part cars,
 * animated 3D walking NPCs, buildings, street lamps, trees, and balanced VFX.
 */
object Renderer3D {

    private data class Vec3(val x: Float, val y: Float, val z: Float)
    private data class CamPt(val r: Float, val u: Float, val d: Float)

    private class Camera(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val pitch: Float,
        val focal: Float,
        val halfW: Float,
        val halfH: Float,
        val nearPlane: Float = 8f
    ) {
        val fx = cos(yaw)
        val fz = sin(yaw)
        val rx = -fz
        val rz = fx
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun toCam(wx: Float, wy: Float, wz: Float): CamPt {
            val dx = wx - x
            val dy = wy - y
            val dz = wz - z
            val r = dx * rx + dz * rz
            val fwd = dx * fx + dz * fz
            val d = fwd * cosP - dy * sinP
            val u = fwd * sinP + dy * cosP
            return CamPt(r, u, d)
        }

        fun project(wx: Float, wy: Float, wz: Float): Offset? {
            val c = toCam(wx, wy, wz)
            if (c.d < nearPlane) return null
            val inv = focal / c.d
            return Offset(halfW + c.r * inv, halfH - c.u * inv)
        }

        fun projectScale(wx: Float, wy: Float, wz: Float): Float {
            val c = toCam(wx, wy, wz)
            return if (c.d < nearPlane) -1f else focal / c.d
        }

        fun horizonY(): Float {
            val dyHorizon = 0f
            val fwd = 10000f
            val d = fwd * cosP - dyHorizon * sinP
            val u = fwd * sinP + dyHorizon * cosP
            return halfH - (u / d.coerceAtLeast(1f)) * focal
        }

        /** Clips a 3D polygon against the near plane and projects to 2D screen Offsets. */
        fun clipAndProject(pts: Array<Vec3>): List<Offset> {
            val camPts = ArrayList<CamPt>(pts.size + 2)
            for (p in pts) camPts.add(toCam(p.x, p.y, p.z))

            val clipped = ArrayList<CamPt>(camPts.size + 2)
            val n = camPts.size
            for (i in 0 until n) {
                val cur = camPts[i]
                val nxt = camPts[(i + 1) % n]
                val curIn = cur.d >= nearPlane
                val nxtIn = nxt.d >= nearPlane
                if (curIn) {
                    clipped.add(cur)
                    if (!nxtIn) {
                        val t = (nearPlane - cur.d) / (nxt.d - cur.d)
                        clipped.add(CamPt(cur.r + (nxt.r - cur.r) * t, cur.u + (nxt.u - cur.u) * t, nearPlane))
                    }
                } else if (nxtIn) {
                    val t = (nearPlane - cur.d) / (nxt.d - cur.d)
                    clipped.add(CamPt(cur.r + (nxt.r - cur.r) * t, cur.u + (nxt.u - cur.u) * t, nearPlane))
                }
            }
            if (clipped.size < 3) return emptyList()
            val out = ArrayList<Offset>(clipped.size)
            for (c in clipped) {
                val inv = focal / c.d
                out.add(Offset(halfW + c.r * inv, halfH - c.u * inv))
            }
            return out
        }
    }

    private data class DepthItem(
        val distSq: Float,
        val draw: DrawScope.() -> Unit
    )

    private val popupPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    private val starPoints = Array(55) { i ->
        Triple(
            ((i * 73 % 100) / 100f),
            ((i * 41 % 58) / 100f),
            1.1f + (i % 3) * 0.6f
        )
    }

    // Reusable buffers to minimize GC churn and sustain smooth 60 FPS
    private val sharedPolyPath = Path()
    private val sharedQueue = ArrayList<DepthItem>(160)

    fun DrawScope.render3DWorld(
        level: LevelDef,
        car: PlayerCarState,
        spec: CarSpec,
        tuning: CarTuning,
        vfx: VfxEngine,
        cameraMode: CameraViewMode,
        timeOfDay: TimeOfDay,
        weather: WeatherMode,
        headlightsOn: Boolean,
        leftBlinker: Boolean,
        rightBlinker: Boolean,
        hazardLights: Boolean,
        parkingAligned: Boolean,
        parkingHoldProgress: Float,
        pulseTime: Float,
        smoothedCamYaw: Float,
        hornActive: Boolean = false,
        graphicsQuality: GraphicsQuality = GraphicsQuality.ULTRA,
        fogLightsOn: Boolean = false,
        highBeamOn: Boolean = false,
        strobeOn: Boolean = false,
        activeCheckpoint: Pair<Float, Float>? = null,
        footState: PlayerFootState? = null
    ) {
        val isOnFoot = footState != null && footState.onFoot
        val isUltra = graphicsQuality == GraphicsQuality.ULTRA
        val isNight = timeOfDay == TimeOfDay.NIGHT
        val isSunset = timeOfDay == TimeOfDay.SUNSET
        val blinkActive = ((pulseTime * 2.5f).toInt() % 2) == 0
        val strobePhase = ((pulseTime * 9.5f).toInt() % 2) == 0

        val fogColor = when {
            isNight -> Color(0xFF0E1626)
            isSunset -> Color(0xFFAE6864)
            weather == WeatherMode.RAIN -> Color(0xFF7B90A4)
            else -> Color(0xFFB5D2EC)
        }

        val shakeAmp = vfx.shakeTrauma * vfx.shakeTrauma * 5.5f
        val sxOff = if (shakeAmp > 0.1f) (Random.nextFloat() * 2f - 1f) * shakeAmp else 0f
        val syOff = if (shakeAmp > 0.1f) (Random.nextFloat() * 2f - 1f) * shakeAmp else 0f

        val speedZoomOut = (car.speedKmh / 280f) * 28f
        val focusX: Float
        val focusZ: Float
        val camDist: Float
        val camHeight: Float
        val camPitch: Float
        val fovFactor: Float

        if (isOnFoot && footState != null) {
            focusX = footState.x
            focusZ = footState.y
            if (cameraMode == CameraViewMode.TOP_DOWN) {
                camDist = 60f
                camHeight = 290f
                camPitch = 1.24f
                fovFactor = 0.92f
            } else {
                camDist = 96f
                camHeight = 46f
                camPitch = 0.25f
                fovFactor = 0.92f
            }
        } else {
            focusX = car.x
            focusZ = car.y
            when (cameraMode) {
                CameraViewMode.CHASE_3D -> {
                    camDist = 148f + speedZoomOut
                    camHeight = 56f + speedZoomOut * 0.18f
                    camPitch = 0.21f
                    fovFactor = 0.90f
                }
                CameraViewMode.FAR_3D -> {
                    camDist = 235f + speedZoomOut
                    camHeight = 96f
                    camPitch = 0.28f
                    fovFactor = 0.86f
                }
                CameraViewMode.HOOD_3D -> {
                    camDist = -22f
                    camHeight = 29f
                    camPitch = 0.08f
                    fovFactor = 0.95f
                }
                CameraViewMode.COCKPIT_3D -> {
                    camDist = 4f
                    camHeight = 32f
                    camPitch = 0.06f
                    fovFactor = 0.92f
                }
                CameraViewMode.TOP_DOWN -> {
                    camDist = 90f
                    camHeight = 360f
                    camPitch = 1.24f
                    fovFactor = 0.92f
                }
            }
        }

        val camX = focusX - cos(smoothedCamYaw) * camDist + sxOff
        val camZ = focusZ - sin(smoothedCamYaw) * camDist
        val camY = camHeight + syOff
        val focal = maxOf(size.width, size.height) * fovFactor * 0.68f
        val cam = Camera(camX, camY, camZ, smoothedCamYaw, camPitch, focal, size.width * 0.5f, size.height * 0.5f)

        val horizonY = cam.horizonY().coerceIn(-size.height * 0.2f, size.height * 0.72f)

        // 1. High-resolution Sky Dome + Sun / Moon / Stars / Drifting Clouds / Distant Skyline
        drawSkyAndSkyline(horizonY, smoothedCamYaw, timeOfDay, weather, fogColor, pulseTime, isUltra)

        // 2. Ground Plane (below horizon)
        val groundColor = when {
            isNight -> Color(0xFF141B25)
            isSunset -> Color(0xFF282830)
            weather == WeatherMode.RAIN -> Color(0xFF2B3538)
            else -> Color(0xFF334336)
        }
        val baseAsphaltColor = when {
            isNight -> Color(0xFF1D232E)
            isSunset -> Color(0xFF2D313B)
            weather == WeatherMode.RAIN -> Color(0xFF252B33)
            else -> Color(0xFF363C47)
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(fogColor, if (level.roads.isNotEmpty()) groundColor else baseAsphaltColor),
                startY = horizonY,
                endY = size.height
            ),
            topLeft = Offset(0f, horizonY),
            size = Size(size.width, (size.height - horizonY).coerceAtLeast(10f))
        )

        // 3. Textured Arena Floor OR City Roads + Lane Lines + Sidewalks
        if (level.roads.isNotEmpty()) {
            draw3DRoads(cam, level.roads, baseAsphaltColor, isNight, fogColor)
        } else {
            draw3DArenaFloor(cam, level.worldWidth, level.worldHeight, baseAsphaltColor, isNight, fogColor)
        }

        // 3b. Scenic Water Zones (Fırat Nehri & Karapınar Gölü)
        for (wz in level.waterZones) {
            val hwx = wz.width * 0.5f
            val hwy = wz.height * 0.5f
            val dSq = (wz.x - cam.x) * (wz.x - cam.x) + (wz.y - cam.z) * (wz.y - cam.z)
            if (dSq > 2600f * 2600f) continue
            val waterCol = when {
                isNight -> Color(0xFF0E2C47)
                isSunset -> Color(0xFF2B4C6F)
                else -> Color(0xFF1E78B4)
            }
            val bankCol = lerpC(Color(0xFFC2B299), fogColor, if (isNight) 0.55f else 0.15f)
            val bankPad = 24f
            drawPoly(
                cam.clipAndProject(
                    arrayOf(
                        Vec3(wz.x - hwx - bankPad, 0.25f, wz.y - hwy - bankPad),
                        Vec3(wz.x + hwx + bankPad, 0.25f, wz.y - hwy - bankPad),
                        Vec3(wz.x + hwx + bankPad, 0.25f, wz.y + hwy + bankPad),
                        Vec3(wz.x - hwx - bankPad, 0.25f, wz.y + hwy + bankPad)
                    )
                ),
                bankCol
            )
            drawPoly(
                cam.clipAndProject(
                    arrayOf(
                        Vec3(wz.x - hwx, 0.5f, wz.y - hwy),
                        Vec3(wz.x + hwx, 0.5f, wz.y - hwy),
                        Vec3(wz.x + hwx, 0.5f, wz.y + hwy),
                        Vec3(wz.x - hwx, 0.5f, wz.y + hwy)
                    )
                ),
                waterCol,
                strokeColor = Color(0xFF81D4FA).copy(alpha = 0.35f),
                strokeWidth = 1.6f
            )
            // Animated water shimmer ripples
            val rippleShift = (pulseTime * 28f) % 140f
            var ry = wz.y - hwy + 70f + rippleShift
            while (ry < wz.y + hwy - 50f) {
                draw3DSegment(cam, wz.x - hwx * 0.65f, 0.8f, ry, wz.x + hwx * 0.45f, 0.8f, ry, Color(0xFFB3E5FC).copy(alpha = if (isNight) 0.14f else 0.34f), 2f)
                ry += 160f
            }
        }

        // 4. Painted Parking Bays & Special Zones on Ground
        for (bay in level.surfaceLines) {
            draw3DParkingBay(cam, bay, Color.White.copy(alpha = 0.28f), false, 0f, pulseTime)
        }
        level.parkingSpot?.let { spot ->
            draw3DParkingBay(cam, spot, if (parkingAligned) Color(0xFF00E676) else Color(0xFFFFC400), true, parkingHoldProgress, pulseTime)
        }
        for (fz in level.fuelZones) {
            draw3DGroundRing(cam, fz.x, fz.y, fz.radius, Color(0xFF00E676), 0.35f)
        }
        for (dz in level.driftZones) {
            draw3DGroundRing(cam, dz.x, dz.y, dz.radius, Color(0xFFFF7A26), 0.35f)
        }
        // Pulsing 3D mission checkpoint target ring & tall vertical light beacon
        activeCheckpoint?.let { (cpx, cpy) ->
            val pulseR = 62f + sin(pulseTime * 6f) * 8f
            draw3DGroundRing(cam, cpx, cpy, pulseR, Color(0xFF00E5FF), 1.2f)
            draw3DGroundRing(cam, cpx, cpy, pulseR * 0.68f, Color(0xFFFFD54F), 1.6f)
            val beaconTop = 175f + sin(pulseTime * 4f) * 18f
            for (k in 0 until 6) {
                val a = (k.toFloat() / 6f) * (PI * 2).toFloat() + pulseTime * 0.9f
                draw3DSegment(
                    cam,
                    cpx + cos(a) * 44f, 1f, cpy + sin(a) * 44f,
                    cpx + cos(a) * 44f, beaconTop, cpy + sin(a) * 44f,
                    Color(0xFF00E5FF).copy(alpha = 0.65f), 2.8f
                )
            }
            // Overhead diamond indicator
            cam.project(cpx, 118f + sin(pulseTime * 5f) * 10f, cpy)?.let { dp ->
                drawCircle(Color(0xFF00E5FF).copy(alpha = 0.3f), 20f, dp)
                drawCircle(Color(0xFFFFD54F), 8f, dp)
            }
        }
        // Expanding golden horn soundwave rings when honking!
        if (hornActive) {
            val phase1 = (pulseTime * 3.4f) % 1f
            val phase2 = (pulseTime * 3.4f + 0.5f) % 1f
            draw3DGroundRing(cam, car.x, car.y, 46f + phase1 * 185f, Color(0xFFFFD54F).copy(alpha = (1f - phase1) * 0.9f), 2.5f)
            draw3DGroundRing(cam, car.x, car.y, 46f + phase2 * 185f, Color(0xFFFFAB00).copy(alpha = (1f - phase2) * 0.75f), 2.5f)
        }

        // 5. Tire Skid Marks on Asphalt
        for (sk in vfx.skids) {
            val d1 = hypot(sk.x1 - cam.x, sk.y1 - cam.z)
            if (d1 > 1050f) continue
            val p1 = cam.project(sk.x1, 0.35f, sk.y1) ?: continue
            val p2 = cam.project(sk.x2, 0.35f, sk.y2) ?: continue
            drawLine(
                color = Color(0xFF0B0E12).copy(alpha = sk.alpha * (1f - d1 / 1150f).coerceIn(0f, 1f)),
                start = p1,
                end = p2,
                strokeWidth = (4.5f * (280f / d1.coerceAtLeast(80f))).coerceIn(1.5f, 8f),
                cap = StrokeCap.Round
            )
        }

        // 6. Player Headlight / Fog / Selektör High-Beam Ground Cones + Çakar Asphalt Glow
        if (headlightsOn && (isNight || isSunset)) {
            draw3DHeadlightBeam(cam, car.x, car.y, car.angle, spec.length * 0.5f, spec.width * 0.34f, if (isNight) 0.24f else 0.12f, 220f, Color(0xFFFFF8DC))
        }
        if (fogLightsOn) {
            draw3DHeadlightBeam(cam, car.x, car.y, car.angle, spec.length * 0.49f, spec.width * 0.40f, if (isNight) 0.28f else 0.16f, 125f, Color(0xFFFFD600))
        }
        if (highBeamOn) {
            draw3DHeadlightBeam(cam, car.x, car.y, car.angle, spec.length * 0.5f, spec.width * 0.44f, if (isNight) 0.42f else 0.22f, 360f, Color(0xFFE0F7FA))
        }
        if (strobeOn) {
            val cA = cos(car.angle)
            val sA = sin(car.angle)
            val strobeSide = if (strobePhase) -1f else 1f
            val strobeCol = if (strobePhase) Color(0xFFFF1744) else Color(0xFF00B0FF)
            val gx = car.x - sA * (spec.width * 0.85f * strobeSide)
            val gz = car.y + cA * (spec.width * 0.85f * strobeSide)
            cam.project(gx, 1.5f, gz)?.let { sp ->
                val sc = cam.projectScale(gx, 1.5f, gz).coerceAtLeast(0.15f)
                val rad = (76f * sc).coerceIn(24f, 165f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(strobeCol.copy(alpha = if (isNight) 0.44f else 0.26f), Color.Transparent), sp, rad),
                    radius = rad,
                    center = sp
                )
            }
        }

        // 7. Dynamic Exhaust Ground Flash Bounce
        if (vfx.exhaustFlashIntensity > 0.05f) {
            val p = cam.project(vfx.exhaustFlashX, 2f, vfx.exhaustFlashY)
            val sc = cam.projectScale(vfx.exhaustFlashX, 2f, vfx.exhaustFlashY)
            if (p != null && sc > 0f) {
                val rad = (44f * sc).coerceIn(18f, 140f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(vfx.exhaustFlashColor).copy(alpha = (0.34f * vfx.exhaustFlashIntensity).coerceAtMost(0.45f)),
                            Color.Transparent
                        ),
                        center = p,
                        radius = rad
                    ),
                    radius = rad,
                    center = p
                )
            }
        }

        // 8. Depth-sorted 3D Objects with fast rear frustum culling & reused queue for smooth 60 FPS
        val drawRange = if (isUltra) 2050f else 1500f
        val maxDrawDistSq = drawRange * drawRange
        val queue = sharedQueue
        queue.clear()

        for (obs in level.obstacles) {
            val dx = obs.cx - cam.x
            val dz = obs.cy - cam.z
            val dSq = dx * dx + dz * dz
            if (dSq > maxDrawDistSq) continue
            // Skip objects well behind the camera (unless oversized building/wall)
            val fwdDot = dx * cam.fx + dz * cam.fz
            if (fwdDot < -260f && obs.width < 420f && obs.height < 420f) continue
            val fogT = (kotlin.math.sqrt(dSq) / drawRange).coerceIn(0f, 0.85f)
            queue.add(DepthItem(dSq) {
                when (obs.type) {
                    ObstacleType.BUILDING -> draw3DLandmarkOrBuilding(
                        cam, obs, fogColor, fogT, isNight, pulseTime
                    )
                    ObstacleType.WALL -> draw3DBox(
                        cam, obs.cx, 0f, obs.cy, obs.width, 22f, obs.height,
                        0f, Color(obs.colorHex), fogColor, fogT, isNight, hasWindows = false
                    )
                    ObstacleType.CURB -> draw3DBox(
                        cam, obs.cx, 0f, obs.cy, obs.width, 5.5f, obs.height,
                        0f, Color(0xFF687488), fogColor, fogT, isNight, hasWindows = false
                    )
                    ObstacleType.CONE -> draw3DCone(cam, obs.cx, obs.cy)
                    ObstacleType.TREE -> draw3DTree(cam, obs.cx, obs.cy, fogColor, fogT)
                    ObstacleType.LAMP_POST -> draw3DLamp(cam, obs.cx, obs.cy, isNight || isSunset)
                    ObstacleType.PARKED_CAR -> draw3DCar(
                        cam = cam,
                        x = obs.cx,
                        z = obs.cy,
                        angleRad = obs.angle,
                        length = obs.width,
                        width = obs.height,
                        bodyStyle = CarBodyStyle.SEDAN,
                        paintColor = Color(obs.colorHex),
                        paintFinish = PaintFinish.METALLIC,
                        carbonHood = false,
                        spoiler = SpoilerType.NONE,
                        exhaustTipCount = 1,
                        exhaustSideExit = false,
                        neonColor = null,
                        wheelAngleRad = 0f,
                        braking = false,
                        reversing = false,
                        headlightsOn = false,
                        leftBlinker = false,
                        rightBlinker = false,
                        exhaustHeat = 0f,
                        isNight = isNight,
                        fogColor = fogColor,
                        fogT = fogT,
                        isTofas = false
                    )
                }
            })
        }

        // Traffic NPC cars (bad drivers flash hazards when slamming brakes!)
        for (tc in level.trafficCars) {
            val dx = tc.x - cam.x
            val dz = tc.y - cam.z
            val dSq = dx * dx + dz * dz
            if (dSq > maxDrawDistSq) continue
            val fwdDot = dx * cam.fx + dz * cam.fz
            if (fwdDot < -140f) continue
            val fogT = (kotlin.math.sqrt(dSq) / drawRange).coerceIn(0f, 0.8f)
            val badHazard = tc.hazardTimer > 0f && blinkActive
            queue.add(DepthItem(dSq) {
                draw3DCar(
                    cam = cam,
                    x = tc.x,
                    z = tc.y,
                    angleRad = tc.angle,
                    length = tc.length,
                    width = tc.width,
                    bodyStyle = CarBodyStyle.SEDAN,
                    paintColor = Color(tc.colorHex),
                    paintFinish = PaintFinish.METALLIC,
                    carbonHood = false,
                    spoiler = if (tc.driverSkill == DriverSkill.BAD) SpoilerType.LIP else SpoilerType.NONE,
                    exhaustTipCount = if (tc.driverSkill == DriverSkill.BAD) 2 else 1,
                    exhaustSideExit = false,
                    neonColor = null,
                    wheelAngleRad = 0f,
                    braking = tc.braking,
                    reversing = false,
                    headlightsOn = isNight || isSunset,
                    leftBlinker = badHazard,
                    rightBlinker = badHazard,
                    exhaustHeat = 0f,
                    isNight = isNight,
                    fogColor = fogColor,
                    fogT = fogT,
                    isTofas = false
                )
            })
        }

        // Animated 3D Walking Pedestrian NPCs
        for (npc in level.npcs) {
            val dx = npc.x - cam.x
            val dz = npc.y - cam.z
            val dSq = dx * dx + dz * dz
            if (dSq > 1300f * 1300f) continue
            queue.add(DepthItem(dSq) {
                draw3DPedestrian(cam, npc, isNight)
            })
        }

        // 3D Fuel & Auto-Repair Station Canopies
        for (fz in level.fuelZones) {
            val dx = fz.x - cam.x
            val dz = fz.y - cam.z
            val dSq = dx * dx + dz * dz
            if (dSq > maxDrawDistSq) continue
            queue.add(DepthItem(dSq) {
                val cw = 112f; val ch = 64f
                for (pxOff in listOf(-cw * 0.44f, cw * 0.44f)) {
                    for (pzOff in listOf(-ch * 0.42f, ch * 0.42f)) {
                        draw3DSegment(cam, fz.x + pxOff, 0f, fz.y + pzOff, fz.x + pxOff, 58f, fz.y + pzOff, Color(0xFFECEFF1), 4f)
                    }
                }
                draw3DBox(cam, fz.x, 56f, fz.y, cw, 11f, ch, 0f, Color(0xFF00C853), fogColor, 0.1f, isNight, hasWindows = false)
                draw3DBox(cam, fz.x, 67f, fz.y, cw - 8f, 3f, ch - 8f, 0f, Color(0xFFECEFF1), fogColor, 0.1f, isNight, hasWindows = false)
            })
        }

        // 3D Speed Trap Radar Camera Poles
        for (trap in level.speedTraps) {
            val dx = trap.x - cam.x
            val dz = trap.y - cam.z
            val dSq = dx * dx + dz * dz
            if (dSq > maxDrawDistSq) continue
            queue.add(DepthItem(dSq) {
                val px = trap.x + trap.width * 0.52f
                draw3DSegment(cam, px, 0f, trap.y, px, 64f, trap.y, Color(0xFFCFD8DC), 3.2f)
                cam.project(px, 66f, trap.y)?.let { rp ->
                    val flash = trap.cooldown > 4.4f
                    drawCircle(if (flash) Color.White else Color(0xFF00D4FF), if (flash) 14f else 5.5f, rp)
                }
            })
        }

        // Pulsing green door boarding ring when walking close to the car
        if (isOnFoot && footState != null) {
            val dCar = hypot(footState.x - car.x, footState.y - car.y)
            if (dCar < 130f) {
                val doorDist = spec.width * 0.5f + 16f
                val dxDoor = car.x + sin(car.angle) * doorDist
                val dzDoor = car.y - cos(car.angle) * doorDist
                val pulseR = 16f + sin(pulseTime * 6f) * 3f
                draw3DGroundRing(cam, dxDoor, dzDoor, pulseR, Color(0xFF00E676), 1.4f)
            }
        }

        // Player Car (always rendered when on foot; skipped in HOOD_3D / COCKPIT_3D while driving!)
        if (isOnFoot || (cameraMode != CameraViewMode.HOOD_3D && cameraMode != CameraViewMode.COCKPIT_3D)) {
            val pdx = car.x - cam.x
            val pdz = car.y - cam.z
            queue.add(DepthItem(pdx * pdx + pdz * pdz) {
                draw3DCar(
                    cam = cam,
                    x = car.x,
                    z = car.y,
                    angleRad = car.angle,
                    length = spec.length,
                    width = spec.width,
                    bodyStyle = spec.bodyStyle,
                    paintColor = tuning.paintColor,
                    paintFinish = tuning.paintFinish,
                    carbonHood = tuning.carbonHood,
                    spoiler = tuning.spoilerType,
                    exhaustTipCount = tuning.exhaustType.tipCount,
                    exhaustSideExit = tuning.exhaustType.sideExit,
                    neonColor = if (tuning.hasNeon) tuning.neonColor else null,
                    wheelAngleRad = car.wheelAngle,
                    braking = car.brakingVisual,
                    reversing = car.reversingVisual,
                    headlightsOn = headlightsOn,
                    leftBlinker = blinkActive && (leftBlinker || hazardLights),
                    rightBlinker = blinkActive && (rightBlinker || hazardLights),
                    exhaustHeat = car.exhaustHeat,
                    isNight = isNight,
                    fogColor = fogColor,
                    fogT = 0f,
                    isTofas = spec.bodyStyle == CarBodyStyle.TOFAS_BOXY,
                    stanceDrop = tuning.stanceDrop,
                    fogLightsOn = fogLightsOn,
                    highBeamOn = highBeamOn,
                    strobeOn = strobeOn,
                    strobePhase = strobePhase,
                    caliperColor = tuning.caliperColor,
                    rimColor = rimColorFor(tuning.rimStyle)
                )
            })
        }

        // Walking Player Character in 3D when outside the car
        if (isOnFoot && footState != null) {
            val fdx = footState.x - cam.x
            val fdz = footState.y - cam.z
            queue.add(DepthItem(fdx * fdx + fdz * fdz) {
                draw3DPlayerCharacter(cam, footState, isNight, pulseTime)
            })
        }

        // Sort farthest to nearest (painter's algorithm)
        queue.sortByDescending { it.distSq }
        for (item in queue) {
            item.draw(this)
        }

        // 9. 3D Projected Smoke, Balanced Exhaust Flames, Shockwaves & Sparks
        for (sm in vfx.smoke) {
            val p = cam.project(sm.x, 4f + (1f - sm.life / sm.maxLife) * 14f, sm.y) ?: continue
            val sc = cam.projectScale(sm.x, 4f, sm.y)
            if (sc <= 0f) continue
            val t = (sm.life / sm.maxLife).coerceIn(0f, 1f)
            val c = if (sm.isDarkExhaust) Color(0xFF282C35) else Color(0xFFE1E8F0)
            drawCircle(
                color = c.copy(alpha = (if (sm.isDarkExhaust) 0.34f else 0.30f) * t),
                radius = (sm.size * sc * 0.72f).coerceIn(2f, 52f),
                center = p
            )
        }

        for (r in vfx.shockwaves) {
            val p = cam.project(r.x, 9f, r.y) ?: continue
            val sc = cam.projectScale(r.x, 9f, r.y)
            if (sc <= 0f) continue
            val t = (r.life / r.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = Color(r.colorHex).copy(alpha = 0.55f * t),
                radius = (r.radius * sc * 0.55f).coerceIn(2f, 55f),
                center = p,
                style = Stroke(width = (3f * t).coerceAtLeast(1f))
            )
        }

        for (f in vfx.flames) {
            val p = cam.project(f.x, 8.5f, f.y) ?: continue
            val sc = cam.projectScale(f.x, 8.5f, f.y)
            if (sc <= 0f) continue
            val t = (f.life / f.maxLife).coerceIn(0f, 1f)
            val rad = (f.size * sc * 0.65f).coerceIn(2.5f, 34f)
            drawCircle(color = Color(f.outerColor).copy(alpha = 0.65f * t), radius = rad * 1.25f, center = p)
            drawCircle(color = Color(f.midColor).copy(alpha = 0.85f * t), radius = rad * 0.85f, center = p)
            drawCircle(color = Color(f.coreColor).copy(alpha = 0.96f * t), radius = rad * 0.45f, center = p)
        }

        for (sp in vfx.sparks) {
            val p1 = cam.project(sp.x, 9f, sp.y) ?: continue
            val p2 = cam.project(sp.x - sp.vx * 0.03f, 9.5f, sp.y - sp.vy * 0.03f) ?: continue
            val t = (sp.life / sp.maxLife).coerceIn(0f, 1f)
            drawLine(Color(sp.colorHex).copy(alpha = t), p1, p2, strokeWidth = 2.4f, cap = StrokeCap.Round)
        }

        // 10. Floating 3D Score / Cash Popups
        for (pop in vfx.popups) {
            val p = cam.project(pop.x, 48f, pop.y) ?: continue
            val t = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            popupPaint.textSize = 26f
            popupPaint.color = pop.colorHex.toInt()
            popupPaint.alpha = (t * 255).toInt().coerceIn(0, 255)
            drawIntoCanvas { c -> c.nativeCanvas.drawText(pop.text, p.x, p.y, popupPaint) }
        }

        // 11. Subtle Hood / Interior Cockpit Overlay (only when inside the car!)
        if (!isOnFoot && cameraMode == CameraViewMode.HOOD_3D) {
            val hoodPath = Path().apply {
                moveTo(size.width * 0.14f, size.height)
                lineTo(size.width * 0.24f, size.height * 0.78f)
                lineTo(size.width * 0.76f, size.height * 0.78f)
                lineTo(size.width * 0.86f, size.height)
                close()
            }
            drawPath(
                hoodPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lerpC(tuning.paintColor, Color.White, 0.18f), lerpC(tuning.paintColor, Color.Black, 0.25f)),
                    startY = size.height * 0.78f,
                    endY = size.height
                )
            )
            drawPath(hoodPath, Color.Black.copy(alpha = 0.45f), style = Stroke(2.5f))
        } else if (!isOnFoot && cameraMode == CameraViewMode.COCKPIT_3D) {
            // Paint-matched front hood visible through the windshield
            val hoodPath = Path().apply {
                moveTo(size.width * 0.22f, size.height * 0.78f)
                lineTo(size.width * 0.30f, size.height * 0.63f)
                lineTo(size.width * 0.70f, size.height * 0.63f)
                lineTo(size.width * 0.78f, size.height * 0.78f)
                close()
            }
            drawPath(hoodPath, lerpC(tuning.paintColor, if (isNight) Color.Black else Color.White, if (isNight) 0.35f else 0.12f))
            drawPath(hoodPath, Color.Black.copy(alpha = 0.35f), style = Stroke(2f))
            // A-Pillars framing the windshield
            val pillarCol = Color(0xFF151921)
            val leftPillar = Path().apply {
                moveTo(0f, 0f); lineTo(size.width * 0.045f, 0f)
                lineTo(size.width * 0.14f, size.height * 0.78f); lineTo(size.width * 0.07f, size.height * 0.78f)
                close()
            }
            val rightPillar = Path().apply {
                moveTo(size.width, 0f); lineTo(size.width * 0.955f, 0f)
                lineTo(size.width * 0.86f, size.height * 0.78f); lineTo(size.width * 0.93f, size.height * 0.78f)
                close()
            }
            drawPath(leftPillar, pillarCol)
            drawPath(rightPillar, pillarCol)
            // Subtle cockpit top visor bar
            drawRect(Color(0xBB0C1016), Offset.Zero, Size(size.width, size.height * 0.05f))
            // Dashboard cowl
            val dashPath = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, size.height * 0.74f)
                lineTo(size.width * 0.25f, size.height * 0.71f)
                lineTo(size.width * 0.75f, size.height * 0.71f)
                lineTo(size.width, size.height * 0.74f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(dashPath, Color(0xFF161B23))
            drawPath(dashPath, Color(0xFF2D3748), style = Stroke(2.2f))
            // RPM shift light glow on dash
            val rpmFrac = (car.rpm / 8500f).coerceIn(0f, 1f)
            val glowCol = if (rpmFrac > 0.82f) Color(0xFFFF1744) else if (rpmFrac > 0.55f) Color(0xFFFF9800) else Color(0xFF00E676)
            drawRect(
                glowCol.copy(alpha = 0.85f),
                Offset(size.width * 0.26f, size.height * 0.74f),
                Size(size.width * 0.14f * rpmFrac, 5f)
            )
            // Live blinking dashboard turn-signal / hazard arrow LEDs!
            val leftLedOn = blinkActive && (leftBlinker || hazardLights)
            val rightLedOn = blinkActive && (rightBlinker || hazardLights)
            drawCircle(
                if (leftLedOn) (if (hazardLights) Color(0xFFFFAB00) else Color(0xFF00E676)) else Color(0xFF202A36),
                radius = 7f,
                center = Offset(size.width * 0.44f, size.height * 0.74f)
            )
            drawCircle(
                if (rightLedOn) (if (hazardLights) Color(0xFFFFAB00) else Color(0xFF00E676)) else Color(0xFF202A36),
                radius = 7f,
                center = Offset(size.width * 0.56f, size.height * 0.74f)
            )
            if (highBeamOn) {
                drawCircle(Color(0xFF00B0FF), radius = 6f, center = Offset(size.width * 0.50f, size.height * 0.74f))
            }
            // Small live steering wheel rim peeking on left side
            val swCx = size.width * 0.30f
            val swCy = size.height * 0.93f
            val swR = size.minDimension * 0.18f
            drawCircle(Color(0xFF202733), swR, Offset(swCx, swCy), style = Stroke(14f))
            val spokeAng = car.wheelAngle * 2.4f
            drawLine(
                Color(0xFF3E4C63),
                Offset(swCx, swCy),
                Offset(swCx + cos(spokeAng) * swR, swCy + sin(spokeAng) * swR),
                strokeWidth = 9f
            )
            drawLine(
                Color(0xFF3E4C63),
                Offset(swCx, swCy),
                Offset(swCx + cos(spokeAng + PI.toFloat()) * swR, swCy + sin(spokeAng + PI.toFloat()) * swR),
                strokeWidth = 9f
            )
            drawCircle(Color(0xFFFF6B1A), 6f, Offset(swCx + cos(spokeAng - PI.toFloat() * 0.5f) * swR, swCy + sin(spokeAng - PI.toFloat() * 0.5f) * swR))
        }

        // 12. Atmospheric Rain Streaks
        if (weather == WeatherMode.RAIN) {
            val rCol = Color(0xFFC7E6FF).copy(alpha = 0.34f)
            for (d in vfx.rain) {
                val rx = d.x * size.width
                val ry = d.y * size.height
                drawLine(rCol, Offset(rx, ry), Offset(rx - d.len * 0.22f, ry + d.len), strokeWidth = 1.6f)
            }
        }
    }

    /** Renders a live 3D rotating car showcase on a sleek studio turntable for Garage & Menu! */
    fun DrawScope.render3DShowroomCar(
        spec: CarSpec,
        tuning: CarTuning,
        orbitAngleRad: Float,
        vfx: VfxEngine,
        isNight: Boolean = true,
        zoomFactor: Float = 1.0f
    ) {
        val camDist = 148f / zoomFactor
        val camHeight = 46f / zoomFactor
        val camX = -cos(orbitAngleRad) * camDist
        val camZ = -sin(orbitAngleRad) * camDist
        val cam = Camera(camX, camHeight, camZ, orbitAngleRad, 0.24f, maxOf(size.width, size.height) * 0.78f, size.width * 0.5f, size.height * 0.52f)

        // Subtle 3D Studio Circular Turntable Ring
        val ringRadius = 72f
        val ringPts = Array(28) { i ->
            val a = (i.toFloat() / 28f) * (PI * 2).toFloat()
            Vec3(cos(a) * ringRadius, 0f, sin(a) * ringRadius)
        }
        val projRing = cam.clipAndProject(ringPts)
        if (projRing.size >= 3) {
            val p = Path().apply {
                moveTo(projRing[0].x, projRing[0].y)
                for (i in 1 until projRing.size) lineTo(projRing[i].x, projRing[i].y)
                close()
            }
            drawPath(p, Color(0xFF1A2230).copy(alpha = 0.9f))
            drawPath(p, (if (tuning.hasNeon) tuning.neonColor else Color(0xFFFF6B1A)).copy(alpha = 0.65f), style = Stroke(3f))
        }

        // Exhaust glow on turntable floor
        if (vfx.exhaustFlashIntensity > 0.04f) {
            val gp = cam.project(vfx.exhaustFlashX, 2f, vfx.exhaustFlashY)
            if (gp != null) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(vfx.exhaustFlashColor).copy(alpha = 0.42f * vfx.exhaustFlashIntensity), Color.Transparent),
                        center = gp,
                        radius = 85f
                    ),
                    radius = 85f,
                    center = gp
                )
            }
        }

        draw3DCar(
            cam = cam,
            x = 0f,
            z = 0f,
            angleRad = 0f,
            length = spec.length,
            width = spec.width,
            bodyStyle = spec.bodyStyle,
            paintColor = tuning.paintColor,
            paintFinish = tuning.paintFinish,
            carbonHood = tuning.carbonHood,
            spoiler = tuning.spoilerType,
            exhaustTipCount = tuning.exhaustType.tipCount,
            exhaustSideExit = tuning.exhaustType.sideExit,
            neonColor = if (tuning.hasNeon) tuning.neonColor else null,
            wheelAngleRad = 0.22f,
            braking = false,
            reversing = false,
            headlightsOn = true,
            leftBlinker = false,
            rightBlinker = false,
            exhaustHeat = vfx.exhaustFlashIntensity.coerceIn(0f, 1f),
            isNight = isNight,
            fogColor = Color.Transparent,
            fogT = 0f,
            isTofas = spec.bodyStyle == CarBodyStyle.TOFAS_BOXY,
            stanceDrop = tuning.stanceDrop,
            fogLightsOn = true,
            caliperColor = tuning.caliperColor,
            rimColor = rimColorFor(tuning.rimStyle)
        )

        // Flames in showroom
        for (f in vfx.flames) {
            val p = cam.project(f.x, 8.5f, f.y) ?: continue
            val sc = cam.projectScale(f.x, 8.5f, f.y)
            if (sc <= 0f) continue
            val t = (f.life / f.maxLife).coerceIn(0f, 1f)
            val rad = (f.size * sc * 0.72f).coerceIn(3f, 36f)
            drawCircle(color = Color(f.outerColor).copy(alpha = 0.65f * t), radius = rad * 1.25f, center = p)
            drawCircle(color = Color(f.midColor).copy(alpha = 0.85f * t), radius = rad * 0.82f, center = p)
            drawCircle(color = Color(f.coreColor).copy(alpha = 0.96f * t), radius = rad * 0.42f, center = p)
        }
    }

    private fun DrawScope.drawSkyAndSkyline(
        horizonY: Float,
        yaw: Float,
        timeOfDay: TimeOfDay,
        weather: WeatherMode,
        fogColor: Color,
        pulseTime: Float = 0f,
        isUltra: Boolean = true
    ) {
        val skyColors = when {
            timeOfDay == TimeOfDay.NIGHT -> listOf(Color(0xFF04070F), Color(0xFF0D1729), Color(0xFF1F304A))
            timeOfDay == TimeOfDay.SUNSET -> listOf(Color(0xFF232852), Color(0xFF8C4A6B), Color(0xFFF28D5A), Color(0xFFFFD393))
            weather == WeatherMode.RAIN -> listOf(Color(0xFF3E5064), Color(0xFF64788E), fogColor)
            else -> listOf(Color(0xFF1E5EA6), Color(0xFF5CA6E6), Color(0xFF9ACAF0), fogColor)
        }
        drawRect(
            brush = Brush.verticalGradient(skyColors, startY = 0f, endY = horizonY.coerceAtLeast(80f)),
            size = Size(size.width, horizonY.coerceAtLeast(80f) + 6f)
        )

        // Stars at night (subtle twinkle in ULTRA)
        if (timeOfDay == TimeOfDay.NIGHT) {
            for ((idx, star) in starPoints.withIndex()) {
                val (sx, sy, r) = star
                val px = ((sx + yaw * 0.14f) % 1f + 1f) % 1f * size.width
                val py = sy * horizonY.coerceAtLeast(100f)
                val alpha = if (isUltra) (0.38f + 0.36f * sin(pulseTime * 2.2f + idx)) else 0.55f
                drawCircle(Color.White.copy(alpha = alpha), r, Offset(px, py))
            }
            val moonX = ((0.72f + yaw * 0.12f) % 1f + 1f) % 1f * size.width
            if (isUltra) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFBBDEFB).copy(alpha = 0.28f), Color.Transparent), Offset(moonX, horizonY * 0.34f), 88f),
                    radius = 88f,
                    center = Offset(moonX, horizonY * 0.34f)
                )
            }
            drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.92f), 20f, Offset(moonX, horizonY * 0.34f))
        } else if (timeOfDay == TimeOfDay.SUNSET || weather == WeatherMode.CLEAR) {
            val sunX = ((0.65f + yaw * 0.12f) % 1f + 1f) % 1f * size.width
            val sunY = if (timeOfDay == TimeOfDay.SUNSET) horizonY * 0.80f else horizonY * 0.30f
            val sunCol = if (timeOfDay == TimeOfDay.SUNSET) Color(0xFFFFB74D) else Color(0xFFFFF59D)
            val haloR = if (isUltra) 130f else 90f
            drawCircle(
                brush = Brush.radialGradient(listOf(sunCol.copy(alpha = 0.58f), Color.Transparent), Offset(sunX, sunY), haloR),
                radius = haloR,
                center = Offset(sunX, sunY)
            )
            drawCircle(sunCol, 24f, Offset(sunX, sunY))
        }

        // Layered soft drifting clouds in ULTRA graphics mode
        if (isUltra && horizonY > 40f) {
            val cloudCol = when {
                timeOfDay == TimeOfDay.NIGHT -> Color(0xFF283A54).copy(alpha = 0.28f)
                timeOfDay == TimeOfDay.SUNSET -> Color(0xFFFFCCBC).copy(alpha = 0.36f)
                weather == WeatherMode.RAIN -> Color(0xFF4F6275).copy(alpha = 0.45f)
                else -> Color.White.copy(alpha = 0.44f)
            }
            for (cIdx in 0..5) {
                val base = (cIdx * 0.19f + pulseTime * 0.008f + yaw * 0.08f)
                val cx = ((base % 1.25f) + 1.25f) % 1.25f * size.width - size.width * 0.12f
                val cy = horizonY * (0.18f + (cIdx % 3) * 0.16f)
                val cw = 120f + (cIdx % 3) * 44f
                drawOval(cloudCol, Offset(cx - cw * 0.5f, cy - 16f), Size(cw, 30f))
                drawOval(cloudCol, Offset(cx - cw * 0.3f, cy - 28f), Size(cw * 0.62f, 28f))
            }
        }

        // Distant Parallax City Skyline Silhouette
        val skyBaseCol = if (timeOfDay == TimeOfDay.NIGHT) Color(0xFF0C1220) else lerpC(fogColor, Color(0xFF1F2B3D), 0.45f)
        val count = 24
        val step = size.width / (count - 4f)
        val scrollPx = (yaw / (PI * 2).toFloat()) * size.width * 2f
        for (i in 0 until count) {
            val h = 24f + ((i * 37 + 19) % 58)
            val w = step * 0.92f
            val x = (((i * step - scrollPx) % (size.width + step * 2f)) + (size.width + step * 2f)) % (size.width + step * 2f) - step
            drawRect(skyBaseCol, Offset(x, horizonY - h), Size(w, h + 4f))
            if (timeOfDay == TimeOfDay.NIGHT && i % 2 == 0) {
                var wy = horizonY - h + 8f
                while (wy < horizonY - 6f) {
                    drawRect(Color(0xFFFFD54F).copy(alpha = 0.38f), Offset(x + w * 0.25f, wy), Size(3.5f, 3.5f))
                    drawRect(Color(0xFF80D8FF).copy(alpha = 0.28f), Offset(x + w * 0.62f, wy), Size(3.5f, 3.5f))
                    wy += 11f
                }
            }
        }
    }

    private fun DrawScope.draw3DArenaFloor(
        cam: Camera,
        w: Float,
        h: Float,
        asphalt: Color,
        isNight: Boolean,
        fogColor: Color
    ) {
        val corners = arrayOf(Vec3(0f, 0f, 0f), Vec3(w, 0f, 0f), Vec3(w, 0f, h), Vec3(0f, 0f, h))
        drawPoly(cam.clipAndProject(corners), asphalt)

        // Subtle asphalt lane/grid lines for strong speed perception
        val gridCol = Color.White.copy(alpha = if (isNight) 0.06f else 0.09f)
        var gx = 0f
        while (gx <= w) {
            draw3DSegment(cam, gx, 0.2f, 0f, gx, 0.2f, h, gridCol, 1.5f)
            gx += 160f
        }
        var gz = 0f
        while (gz <= h) {
            draw3DSegment(cam, 0f, 0.2f, gz, w, 0.2f, gz, gridCol, 1.5f)
            gz += 160f
        }
    }

    private fun DrawScope.draw3DRoads(
        cam: Camera,
        roads: List<RoadStrip>,
        asphalt: Color,
        isNight: Boolean,
        fogColor: Color
    ) {
        val sidewalkCol = if (isNight) Color(0xFF28303E) else Color(0xFF5C6673)
        val lineCol = Color(0xFFFFD54F).copy(alpha = 0.72f)
        for (r in roads) {
            val l = r.x - r.width / 2f
            val rt = r.x + r.width / 2f
            val t = r.y - r.height / 2f
            val b = r.y + r.height / 2f
            // Sidewalk outer slab
            val pad = 36f
            drawPoly(cam.clipAndProject(arrayOf(Vec3(l - pad, 0.1f, t - pad), Vec3(rt + pad, 0.1f, t - pad), Vec3(rt + pad, 0.1f, b + pad), Vec3(l - pad, 0.1f, b + pad))), sidewalkCol)
            // Asphalt roadbed
            drawPoly(cam.clipAndProject(arrayOf(Vec3(l, 0.2f, t), Vec3(rt, 0.2f, t), Vec3(rt, 0.2f, b), Vec3(l, 0.2f, b))), asphalt)
        }
        // Center dashed lane dividers
        for (r in roads) {
            if (r.horizontal) {
                var sx = r.x - r.width / 2f
                while (sx < r.x + r.width / 2f) {
                    draw3DSegment(cam, sx, 0.4f, r.y, (sx + 48f).coerceAtMost(r.x + r.width / 2f), 0.4f, r.y, lineCol, 2.8f)
                    sx += 98f
                }
            } else {
                var sz = r.y - r.height / 2f
                while (sz < r.y + r.height / 2f) {
                    draw3DSegment(cam, r.x, 0.4f, sz, r.x, 0.4f, (sz + 48f).coerceAtMost(r.y + r.height / 2f), lineCol, 2.8f)
                    sz += 98f
                }
            }
        }
    }

    private fun DrawScope.draw3DParkingBay(
        cam: Camera,
        spot: ParkingSpot,
        color: Color,
        isTarget: Boolean,
        holdProgress: Float,
        pulseTime: Float
    ) {
        val c = cos(spot.angle)
        val s = sin(spot.angle)
        val hl = spot.length * 0.5f
        val hw = spot.width * 0.5f
        fun corner(lx: Float, lz: Float) = Vec3(spot.x + lx * c - lz * s, 0.5f, spot.y + lx * s + lz * c)
        val quad = arrayOf(corner(-hl, -hw), corner(hl, -hw), corner(hl, hw), corner(-hl, hw))
        val proj = cam.clipAndProject(quad)
        if (proj.size >= 3) {
            val fillAlpha = if (isTarget) 0.22f + 0.12f * sin(pulseTime * 4f) else 0.08f
            drawPoly(proj, color.copy(alpha = fillAlpha), strokeColor = color, strokeWidth = if (isTarget) 3.5f else 2f)
        }
        if (isTarget) {
            // Subtle floating vertical corner marker beacons so target is immediately readable in 3D!
            val beaconH = 38f + sin(pulseTime * 3f) * 5f
            for (pt in quad) {
                draw3DSegment(cam, pt.x, 0.5f, pt.z, pt.x, beaconH, pt.z, color.copy(alpha = 0.72f), 2.5f)
            }
            if (holdProgress > 0.02f) {
                val p = cam.project(spot.x, 42f, spot.y)
                if (p != null) {
                    drawCircle(Color(0xFF00E676).copy(alpha = 0.85f), 14f, p, style = Stroke(4f))
                }
            }
        }
    }

    private fun DrawScope.draw3DGroundRing(cam: Camera, x: Float, z: Float, radius: Float, color: Color, y: Float) {
        val segs = 20
        for (i in 0 until segs) {
            val a1 = (i.toFloat() / segs) * (PI * 2).toFloat()
            val a2 = ((i + 1).toFloat() / segs) * (PI * 2).toFloat()
            draw3DSegment(cam, x + cos(a1) * radius, y, z + sin(a1) * radius, x + cos(a2) * radius, y, z + sin(a2) * radius, color.copy(alpha = 0.72f), 3f)
        }
    }

    private fun DrawScope.draw3DHeadlightBeam(
        cam: Camera,
        x: Float,
        z: Float,
        angle: Float,
        frontOffset: Float,
        halfSpread: Float,
        alpha: Float,
        len: Float = 210f,
        beamColor: Color = Color(0xFFFFF8DC)
    ) {
        val c = cos(angle)
        val s = sin(angle)
        fun p(lx: Float, lz: Float) = Vec3(x + lx * c - lz * s, 0.7f, z + lx * s + lz * c)
        val poly = arrayOf(
            p(frontOffset, -halfSpread),
            p(frontOffset, halfSpread),
            p(frontOffset + len, halfSpread * 3.1f),
            p(frontOffset + len, -halfSpread * 3.1f)
        )
        drawPoly(cam.clipAndProject(poly), beamColor.copy(alpha = alpha))
    }

    private fun rimColorFor(style: RimStyle): Color = when (style) {
        RimStyle.STOCK -> Color(0xFFCFD8DC)
        RimStyle.MULTI_SPOKE -> Color(0xFFFFD54F) // Classic gold BBS look
        RimStyle.DEEP_DISH -> Color(0xFFECEFF1)   // Mirror chrome lip
        RimStyle.CARBON_AERO -> Color(0xFF78909C) // Dark gunmetal aero
    }

    private fun DrawScope.draw3DLandmarkOrBuilding(
        cam: Camera,
        obs: WorldObstacle,
        fogColor: Color,
        fogT: Float,
        isNight: Boolean,
        pulseTime: Float
    ) {
        when (obs.landmarkKind) {
            "CLOCK_TOWER" -> {
                // Yavuzeli Saat Kulesi: stepped stone pedestal + clock tower + glowing clock dial + spire!
                draw3DBox(cam, obs.cx, 0f, obs.cy, 74f, 18f, 74f, 0f, Color(0xFFB5A38A), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx, 18f, obs.cy, 44f, 118f, 44f, 0f, Color(0xFFE0CFB2), fogColor, fogT, isNight, false)
                // Illuminated clock face dials
                for (dxOff in listOf(-22.5f, 22.5f)) {
                    cam.project(obs.cx + dxOff, 114f, obs.cy)?.let { cp ->
                        val sc = cam.projectScale(obs.cx + dxOff, 114f, obs.cy).coerceAtLeast(0.1f)
                        drawCircle(Color(0xFFFFF8E1), (10f * sc).coerceIn(2.5f, 24f), cp)
                        drawCircle(Color(0xFF1E293B), (10f * sc).coerceIn(2.5f, 24f), cp, style = Stroke(1.8f))
                    }
                }
                for (dzOff in listOf(-22.5f, 22.5f)) {
                    cam.project(obs.cx, 114f, obs.cy + dzOff)?.let { cp ->
                        val sc = cam.projectScale(obs.cx, 114f, obs.cy + dzOff).coerceAtLeast(0.1f)
                        drawCircle(Color(0xFFFFF8E1), (10f * sc).coerceIn(2.5f, 24f), cp)
                        drawCircle(Color(0xFF1E293B), (10f * sc).coerceIn(2.5f, 24f), cp, style = Stroke(1.8f))
                    }
                }
                // Conical dark slate spire
                val apex = cam.project(obs.cx, 178f, obs.cy)
                if (apex != null) {
                    val corners = arrayOf(
                        cam.project(obs.cx - 24f, 136f, obs.cy - 24f),
                        cam.project(obs.cx + 24f, 136f, obs.cy - 24f),
                        cam.project(obs.cx + 24f, 136f, obs.cy + 24f),
                        cam.project(obs.cx - 24f, 136f, obs.cy + 24f)
                    )
                    for (i in 0..3) {
                        val a = corners[i] ?: continue
                        val b = corners[(i + 1) % 4] ?: continue
                        drawPoly(listOf(a, b, apex), lerpC(Color(0xFF2B3D4F), fogColor, fogT))
                    }
                }
            }
            "MOSQUE" -> {
                // Yavuzeli Merkez Cami: stone base + dome + tall minaret!
                draw3DBox(cam, obs.cx, 0f, obs.cy, obs.width, 64f, obs.height, 0f, Color(0xFFE6DEC8), fogColor, fogT, isNight, true)
                cam.project(obs.cx, 78f, obs.cy)?.let { dp ->
                    val sc = cam.projectScale(obs.cx, 78f, obs.cy).coerceAtLeast(0.1f)
                    drawCircle(lerpC(Color(0xFF546E7A), fogColor, fogT), (52f * sc).coerceIn(8f, 120f), dp)
                    drawCircle(lerpC(Color(0xFF78909C), fogColor, fogT), (36f * sc).coerceIn(5f, 84f), Offset(dp.x - 4f * sc, dp.y - 6f * sc))
                }
                val mx = obs.cx + obs.width * 0.42f
                val mz = obs.cy + obs.height * 0.4f
                draw3DBox(cam, mx, 0f, mz, 18f, 152f, 18f, 0f, Color(0xFFEDE6D6), fogColor, fogT, isNight, false)
                val tip = cam.project(mx, 185f, mz)
                val bl = cam.project(mx - 10f, 152f, mz)
                val br = cam.project(mx + 10f, 152f, mz)
                if (tip != null && bl != null && br != null) {
                    drawPoly(listOf(bl, br, tip), Color(0xFF37474F))
                    drawCircle(Color(0xFFFFD54F), 3.5f, tip)
                }
            }
            "RUMKALE" -> {
                // Iconic limestone Rumkale citadel overlooking Fırat Nehri!
                draw3DBox(cam, obs.cx, 0f, obs.cy, obs.width, 96f, obs.height, 0f, Color(0xFF9C8365), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx - obs.width * 0.42f, 0f, obs.cy + obs.height * 0.36f, 64f, 138f, 64f, 0f, Color(0xFFB3997A), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx + obs.width * 0.40f, 0f, obs.cy + obs.height * 0.36f, 58f, 128f, 58f, 0f, Color(0xFFAB9070), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx, 96f, obs.cy, 120f, 44f, 96f, 0f, Color(0xFFC4AA8B), fogColor, fogT, isNight, true)
            }
            "GOV_HALL" -> {
                // Hükümet Konağı + waving Turkish flag pole!
                draw3DBox(cam, obs.cx, 0f, obs.cy, obs.width, 96f, obs.height, 0f, Color(0xFFD2BFA6), fogColor, fogT, isNight, true)
                draw3DBox(cam, obs.cx, 96f, obs.cy, obs.width * 0.45f, 16f, obs.height * 0.5f, 0f, Color(0xFFB8A28A), fogColor, fogT, isNight, false)
                val poleX = obs.cx
                val poleZ = obs.cy + obs.height * 0.5f + 26f
                draw3DSegment(cam, poleX, 0f, poleZ, poleX, 126f, poleZ, Color(0xFFCFD8DC), 2.5f)
                val wave = sin(pulseTime * 4.2f) * 5f
                val f0 = cam.project(poleX, 124f, poleZ)
                val f1 = cam.project(poleX + 26f, 122f + wave * 0.4f, poleZ + wave)
                val f2 = cam.project(poleX + 26f, 108f + wave * 0.4f, poleZ + wave)
                val f3 = cam.project(poleX, 108f, poleZ)
                if (f0 != null && f1 != null && f2 != null && f3 != null) {
                    drawPoly(listOf(f0, f1, f2, f3), Color(0xFFE30A17))
                }
            }
            "GAZIANTEP_CASTLE" -> {
                // Iconic hilltop Gaziantep Kalesi with thick limestone walls, 4 corner bastions & waving flag!
                draw3DBox(cam, obs.cx, 0f, obs.cy, obs.width + 24f, 44f, obs.height + 24f, 0f, Color(0xFF7D6B56), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx, 44f, obs.cy, obs.width, 72f, obs.height, 0f, Color(0xFFC4AB88), fogColor, fogT, isNight, false)
                for (bx in listOf(-obs.width * 0.48f, obs.width * 0.48f)) {
                    for (bz in listOf(-obs.height * 0.48f, obs.height * 0.48f)) {
                        draw3DBox(cam, obs.cx + bx, 44f, obs.cy + bz, 52f, 92f, 52f, 0f, Color(0xFFD6BE9A), fogColor, fogT, isNight, false)
                    }
                }
                val poleX = obs.cx; val poleZ = obs.cy
                draw3DSegment(cam, poleX, 116f, poleZ, poleX, 185f, poleZ, Color(0xFFECEFF1), 2.8f)
                val wave = sin(pulseTime * 4.5f) * 6f
                val f0 = cam.project(poleX, 182f, poleZ)
                val f1 = cam.project(poleX + 34f, 180f + wave * 0.3f, poleZ + wave)
                val f2 = cam.project(poleX + 34f, 160f + wave * 0.3f, poleZ + wave)
                val f3 = cam.project(poleX, 160f, poleZ)
                if (f0 != null && f1 != null && f2 != null && f3 != null) {
                    drawPoly(listOf(f0, f1, f2, f3), Color(0xFFE30A17))
                }
            }
            "STADIUM" -> {
                // Gaziantep Stadyumu (dark modern arena + crimson ribbon + 4 glowing floodlights!)
                draw3DBox(cam, obs.cx, 0f, obs.cy, obs.width, 72f, obs.height, 0f, Color(0xFF23262F), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx, 72f, obs.cy, obs.width + 12f, 18f, obs.height + 12f, 0f, Color(0xFFD32F2F), fogColor, fogT, isNight, false)
                draw3DBox(cam, obs.cx, 90f, obs.cy, obs.width * 0.72f, 6f, obs.height * 0.65f, 0f, Color(0xFF2E7D32), fogColor, fogT, isNight, false)
                if (isNight) {
                    for (fx in listOf(-obs.width * 0.5f, obs.width * 0.5f)) {
                        for (fz in listOf(-obs.height * 0.5f, obs.height * 0.5f)) {
                            cam.project(obs.cx + fx, 118f, obs.cy + fz)?.let { lp ->
                                drawCircle(Color(0xFFFFFDE7).copy(alpha = 0.75f), 8f, lp)
                            }
                        }
                    }
                }
            }
            else -> draw3DBox(
                cam, obs.cx, 0f, obs.cy, obs.width, obs.heightExtrude * 3.1f, obs.height,
                0f, Color(obs.colorHex), fogColor, fogT, isNight, hasWindows = true
            )
        }
    }

    private fun DrawScope.draw3DBox(
        cam: Camera,
        cx: Float,
        baseY: Float,
        cz: Float,
        wX: Float,
        hY: Float,
        wZ: Float,
        angleRad: Float,
        color: Color,
        fogColor: Color,
        fogT: Float,
        isNight: Boolean,
        hasWindows: Boolean
    ) {
        val hx = wX * 0.5f
        val hz = wZ * 0.5f
        val c = cos(angleRad)
        val s = sin(angleRad)
        fun pt(lx: Float, ly: Float, lz: Float) = Vec3(cx + lx * c - lz * s, baseY + ly, cz + lx * s + lz * c)

        val b0 = pt(-hx, 0f, -hz)
        val b1 = pt(hx, 0f, -hz)
        val b2 = pt(hx, 0f, hz)
        val b3 = pt(-hx, 0f, hz)
        val t0 = pt(-hx, hY, -hz)
        val t1 = pt(hx, hY, -hz)
        val t2 = pt(hx, hY, hz)
        val t3 = pt(-hx, hY, hz)

        val base = lerpC(color, fogColor, fogT)
        val topCol = lerpC(lerpC(color, Color.White, 0.14f), fogColor, fogT)
        val shadeA = lerpC(lerpC(color, Color.Black, 0.18f), fogColor, fogT)
        val shadeB = lerpC(lerpC(color, Color.Black, 0.34f), fogColor, fogT)

        // Draw faces ordered roughly toward camera (only visible faces!)
        val faces = listOf(
            Triple(arrayOf(b0, b1, t1, t0), shadeA, Vec3(cx, baseY + hY * 0.5f, cz - hz)),
            Triple(arrayOf(b2, b3, t3, t2), shadeB, Vec3(cx, baseY + hY * 0.5f, cz + hz)),
            Triple(arrayOf(b1, b2, t2, t1), shadeB, Vec3(cx + hx, baseY + hY * 0.5f, cz)),
            Triple(arrayOf(b3, b0, t0, t3), shadeA, Vec3(cx - hx, baseY + hY * 0.5f, cz))
        ).sortedByDescending { (_, _, fc) ->
            val dx = fc.x - cam.x
            val dz = fc.z - cam.z
            dx * dx + dz * dz
        }

        for ((quad, fCol, _) in faces) {
            val proj = cam.clipAndProject(quad)
            drawPoly(proj, fCol, strokeColor = lerpC(base, Color.Black, 0.25f), strokeWidth = 1f)
            // Subtle architectural lit windows at night/sunset on tall buildings
            if (hasWindows && fogT < 0.72f && proj.size >= 4 && hY > 45f) {
                val winCol = if (isNight) Color(0xFFFFD54F).copy(alpha = 0.52f * (1f - fogT)) else Color(0xFF90CAF9).copy(alpha = 0.28f)
                val rows = ((hY / 28f).toInt()).coerceIn(1, 3)
                for (r in 1..rows) {
                    val fy = r.toFloat() / (rows + 1f)
                    for (colIdx in 1..3) {
                        val fx = colIdx / 4f
                        val wx1 = quad[0].x + (quad[1].x - quad[0].x) * fx
                        val wz1 = quad[0].z + (quad[1].z - quad[0].z) * fx
                        val wp = cam.project(wx1, baseY + hY * fy, wz1)
                        val sc = cam.projectScale(wx1, baseY + hY * fy, wz1)
                        if (wp != null && sc > 0.2f && ((r + colIdx) % 2 == 0 || !isNight)) {
                            drawRect(winCol, Offset(wp.x - 3f * sc, wp.y - 4f * sc), Size(6f * sc, 8f * sc))
                        }
                    }
                }
            }
        }
        // Roof
        if (cam.y > baseY + hY) {
            drawPoly(cam.clipAndProject(arrayOf(t0, t1, t2, t3)), topCol)
        }
    }

    private fun DrawScope.draw3DCone(cam: Camera, x: Float, z: Float) {
        val bp = cam.project(x, 0f, z) ?: return
        val tp = cam.project(x, 12f, z) ?: return
        val sc = cam.projectScale(x, 0f, z)
        if (sc <= 0f) return
        val bw = (7.5f * sc).coerceIn(2f, 22f)
        val tw = (2.2f * sc).coerceIn(1f, 7f)
        val p = Path().apply {
            moveTo(bp.x - bw, bp.y)
            lineTo(bp.x + bw, bp.y)
            lineTo(tp.x + tw, tp.y)
            lineTo(tp.x - tw, tp.y)
            close()
        }
        drawPath(p, Color(0xFFFF6D00))
        drawLine(Color.White, Offset((bp.x + tp.x) * 0.5f - bw * 0.6f, (bp.y + tp.y) * 0.5f), Offset((bp.x + tp.x) * 0.5f + bw * 0.6f, (bp.y + tp.y) * 0.5f), strokeWidth = (2.5f * sc).coerceIn(1f, 6f))
    }

    private fun DrawScope.draw3DTree(cam: Camera, x: Float, z: Float, fogColor: Color, fogT: Float) {
        val base = cam.project(x, 0f, z) ?: return
        val mid = cam.project(x, 34f, z) ?: return
        val top = cam.project(x, 62f, z) ?: return
        val sc = cam.projectScale(x, 34f, z)
        if (sc <= 0f) return
        drawCircle(Color.Black.copy(alpha = 0.25f), (22f * sc).coerceIn(4f, 65f), base)
        drawLine(lerpC(Color(0xFF5D4037), fogColor, fogT), base, mid, strokeWidth = (7f * sc).coerceIn(2f, 18f))
        val r = (24f * sc).coerceIn(4f, 75f)
        drawCircle(lerpC(Color(0xFF1B5E20), fogColor, fogT), r, mid)
        drawCircle(lerpC(Color(0xFF2E7D32), fogColor, fogT), r * 0.82f, Offset(top.x, (mid.y + top.y) * 0.5f))
    }

    private fun DrawScope.draw3DLamp(cam: Camera, x: Float, z: Float, lit: Boolean) {
        val base = cam.project(x, 0f, z) ?: return
        val top = cam.project(x, 78f, z) ?: return
        val sc = cam.projectScale(x, 78f, z)
        if (sc <= 0f) return
        if (lit) {
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFE082).copy(alpha = 0.20f), Color.Transparent), base, (75f * sc).coerceIn(10f, 140f)),
                radius = (75f * sc).coerceIn(10f, 140f),
                center = base
            )
        }
        drawLine(Color(0xFF3E4A59), base, top, strokeWidth = (3.5f * sc).coerceIn(1f, 8f))
        drawCircle(if (lit) Color(0xFFFFF59D) else Color(0xFF90A4AE), (5f * sc).coerceIn(2f, 13f), top)
    }

    /** Animated 3D Walking Pedestrian NPC! */
    private fun DrawScope.draw3DPedestrian(cam: Camera, npc: PedestrianNpc, isNight: Boolean) {
        val base = cam.project(npc.x, 0f, npc.zSafe()) ?: return
        val sc = cam.projectScale(npc.x, 16f, npc.zSafe())
        if (sc <= 0.1f) return

        val stride = sin(npc.walkPhase) * (if (npc.speed > 0f) 4.5f else 0.8f)
        val c = cos(npc.angle)
        val s = sin(npc.angle)
        val hip = cam.project(npc.x, 12f, npc.zSafe()) ?: return
        val shoulder = cam.project(npc.x, 24f, npc.zSafe()) ?: return
        val head = cam.project(npc.x, 30f, npc.zSafe()) ?: return
        val footL = cam.project(npc.x + c * stride - s * 2.5f, 0f, npc.zSafe() + s * stride + c * 2.5f) ?: base
        val footR = cam.project(npc.x - c * stride + s * 2.5f, 0f, npc.zSafe() - s * stride - c * 2.5f) ?: base
        val armL = cam.project(npc.x - c * stride * 0.7f - s * 4.5f, 14f, npc.zSafe() - s * stride * 0.7f + c * 4.5f) ?: hip
        val armR = cam.project(npc.x + c * stride * 0.7f + s * 4.5f, 14f, npc.zSafe() + s * stride * 0.7f - c * 4.5f) ?: hip

        // Soft ground shadow
        drawCircle(Color.Black.copy(alpha = if (isNight) 0.42f else 0.28f), (6.5f * sc).coerceIn(2f, 18f), base)
        // Legs
        val legW = (3.4f * sc).coerceIn(1.5f, 10f)
        drawLine(Color(npc.pantsColorHex), hip, footL, strokeWidth = legW, cap = StrokeCap.Round)
        drawLine(Color(npc.pantsColorHex), hip, footR, strokeWidth = legW, cap = StrokeCap.Round)
        // Torso jacket
        drawLine(Color(npc.shirtColorHex), hip, shoulder, strokeWidth = (7.2f * sc).coerceIn(2.5f, 22f), cap = StrokeCap.Round)
        // Arms
        drawLine(Color(npc.shirtColorHex), shoulder, armL, strokeWidth = (2.8f * sc).coerceIn(1.2f, 8f), cap = StrokeCap.Round)
        drawLine(Color(npc.shirtColorHex), shoulder, armR, strokeWidth = (2.8f * sc).coerceIn(1.2f, 8f), cap = StrokeCap.Round)
        // Head
        drawCircle(Color(npc.skinColorHex), (4.2f * sc).coerceIn(1.8f, 14f), head)
    }

    private fun PedestrianNpc.zSafe(): Float = this.y

    /** Animated 3D Player Character when walking outside the car (with racing jacket, sneakers & subtle ring). */
    private fun DrawScope.draw3DPlayerCharacter(
        cam: Camera,
        foot: PlayerFootState,
        isNight: Boolean,
        pulseTime: Float
    ) {
        val base = cam.project(foot.x, 0f, foot.y) ?: return
        val sc = cam.projectScale(foot.x, 16f, foot.y)
        if (sc <= 0.1f) return

        // Subtle cyan ground ring so player always stands out clearly in traffic
        draw3DGroundRing(cam, foot.x, foot.y, 11.5f + sin(pulseTime * 3.5f) * 1.2f, Color(0xFF00E5FF).copy(alpha = 0.72f), 0.7f)

        val strideAmt = if (foot.isMoving) (if (foot.isRunning) 7.5f else 5.2f) else 0.5f
        val stride = sin(foot.walkPhase) * strideAmt
        val bob = if (foot.isMoving) abs(sin(foot.walkPhase)) * (if (foot.isRunning) 2.8f else 1.4f) else 0f
        val c = cos(foot.angle)
        val s = sin(foot.angle)
        val hip = cam.project(foot.x, 13f + bob, foot.y) ?: return
        val shoulder = cam.project(foot.x, 26f + bob, foot.y) ?: return
        val head = cam.project(foot.x, 32.5f + bob, foot.y) ?: return
        val footL = cam.project(foot.x + c * stride - s * 2.8f, 0.5f, foot.y + s * stride + c * 2.8f) ?: base
        val footR = cam.project(foot.x - c * stride + s * 2.8f, 0.5f, foot.y - s * stride - c * 2.8f) ?: base
        val armL = cam.project(foot.x - c * stride * 0.85f - s * 5.2f, 15f + bob, foot.y - s * stride * 0.85f + c * 5.2f) ?: hip
        val armR = cam.project(foot.x + c * stride * 0.85f + s * 5.2f, 15f + bob, foot.y + s * stride * 0.85f - c * 5.2f) ?: hip

        // Ground shadow
        drawCircle(Color.Black.copy(alpha = if (isNight) 0.52f else 0.36f), (7.8f * sc).coerceIn(3f, 22f), base)
        // Jeans & sneakers
        val legW = (3.8f * sc).coerceIn(1.8f, 11f)
        drawLine(Color(0xFF1F2A3A), hip, footL, strokeWidth = legW, cap = StrokeCap.Round)
        drawLine(Color(0xFF1F2A3A), hip, footR, strokeWidth = legW, cap = StrokeCap.Round)
        drawCircle(Color(0xFFECEFF1), (2.2f * sc).coerceIn(1.4f, 6f), footL)
        drawCircle(Color(0xFFECEFF1), (2.2f * sc).coerceIn(1.4f, 6f), footR)
        // Sporty Crimson-Orange Racing Jacket
        drawLine(Color(0xFFFF5722), hip, shoulder, strokeWidth = (8.4f * sc).coerceIn(3f, 26f), cap = StrokeCap.Round)
        drawLine(Color(0xFFECEFF1), hip, shoulder, strokeWidth = (2.1f * sc).coerceIn(1f, 6f), cap = StrokeCap.Round)
        // Arms
        drawLine(Color(0xFFFF5722), shoulder, armL, strokeWidth = (3.1f * sc).coerceIn(1.4f, 9f), cap = StrokeCap.Round)
        drawLine(Color(0xFFFF5722), shoulder, armR, strokeWidth = (3.1f * sc).coerceIn(1.4f, 9f), cap = StrokeCap.Round)
        // Head & dark hair cap
        drawCircle(Color(0xFFE0B18F), (4.8f * sc).coerceIn(2f, 15f), head)
        drawCircle(Color(0xFF1E1A18), (4.2f * sc).coerceIn(1.8f, 13f), Offset(head.x, head.y - 1.6f * sc))
    }

    /** True 3D cylindrical wheel renderer (tire tread + sidewall + alloy rim + 5 spokes + steering turn). */
    private fun DrawScope.draw3DWheel(
        cam: Camera,
        cx: Float,
        cz: Float,
        carAngleRad: Float,
        wheelSteerRad: Float,
        tireRadius: Float,
        tireWidth: Float,
        isRightSide: Boolean,
        caliperColor: Color = Color(0xFFE53935),
        rimColor: Color = Color(0xFFCFD8DC)
    ) {
        val totalAngle = carAngleRad + wheelSteerRad
        val fwdX = cos(totalAngle)
        val fwdZ = sin(totalAngle)
        val outSign = if (isRightSide) 1f else -1f
        val axX = -sin(totalAngle) * outSign
        val axZ = cos(totalAngle) * outSign
        val hw = tireWidth * 0.5f
        val segments = 10

        val innerPts = Array(segments) { i ->
            val a = (i.toFloat() / segments) * (PI * 2).toFloat()
            val ca = cos(a) * tireRadius
            val sa = sin(a) * tireRadius
            Vec3(cx + fwdX * ca - axX * hw, tireRadius + sa, cz + fwdZ * ca - axZ * hw)
        }
        val outerPts = Array(segments) { i ->
            val a = (i.toFloat() / segments) * (PI * 2).toFloat()
            val ca = cos(a) * tireRadius
            val sa = sin(a) * tireRadius
            Vec3(cx + fwdX * ca + axX * hw, tireRadius + sa, cz + fwdZ * ca + axZ * hw)
        }

        // Draw rubber tire tread quads sorted farthest-to-nearest so top/near tread never gets clipped by bottom/far tread
        val treadCol = Color(0xFF15181E)
        val treadHighlight = Color(0xFF232832)
        val sortedSegs = (0 until segments).sortedByDescending { i ->
            val nxt = (i + 1) % segments
            val mx = (innerPts[i].x + outerPts[nxt].x) * 0.5f - cam.x
            val my = (innerPts[i].y + outerPts[nxt].y) * 0.5f - cam.y
            val mz = (innerPts[i].z + outerPts[nxt].z) * 0.5f - cam.z
            mx * mx + my * my + mz * mz
        }
        for (i in sortedSegs) {
            val nxt = (i + 1) % segments
            val quad = arrayOf(innerPts[i], innerPts[nxt], outerPts[nxt], outerPts[i])
            val shade = if (i in 1..4) treadHighlight else treadCol
            drawPoly(cam.clipAndProject(quad), shade)
        }

        // Draw outer tire sidewall & alloy rim ONLY if facing toward the camera
        val faceCenter = Vec3(cx + axX * hw, tireRadius, cz + axZ * hw)
        val toCamX = cam.x - faceCenter.x
        val toCamZ = cam.z - faceCenter.z
        val dotOut = toCamX * axX + toCamZ * axZ

        if (dotOut > -2f) {
            val projOuter = cam.clipAndProject(outerPts)
            drawPoly(projOuter, Color(0xFF1C2027), strokeColor = Color(0xFF0A0C0F), strokeWidth = 1.1f)

            // Recessed alloy rim ring
            val rimR = tireRadius * 0.62f
            val rimPts = Array(segments) { i ->
                val a = (i.toFloat() / segments) * (PI * 2).toFloat()
                val ca = cos(a) * rimR
                val sa = sin(a) * rimR
                Vec3(cx + fwdX * ca + axX * (hw + 0.15f), tireRadius + sa, cz + fwdZ * ca + axZ * (hw + 0.15f))
            }
            drawPoly(cam.clipAndProject(rimPts), Color(0xFF262D38), strokeColor = rimColor, strokeWidth = 1.3f)

            // Brake caliper peeking behind spokes
            val calPos = Vec3(cx - fwdX * rimR * 0.35f + axX * (hw + 0.2f), tireRadius + rimR * 0.22f, cz - fwdZ * rimR * 0.35f + axZ * (hw + 0.2f))
            cam.project(calPos.x, calPos.y, calPos.z)?.let { cp ->
                val sc = cam.projectScale(calPos.x, calPos.y, calPos.z).coerceAtLeast(0.2f)
                drawCircle(caliperColor, (2.2f * sc).coerceIn(1.5f, 6f), cp)
            }

            // 5-spoke metallic alloy wheel detail
            val hub = Vec3(cx + axX * (hw + 0.25f), tireRadius, cz + axZ * (hw + 0.25f))
            for (k in 0 until 5) {
                val a = (k.toFloat() / 5f) * (PI * 2).toFloat()
                val rimTip = Vec3(
                    cx + fwdX * cos(a) * rimR + axX * (hw + 0.25f),
                    tireRadius + sin(a) * rimR,
                    cz + fwdZ * cos(a) * rimR + axZ * (hw + 0.25f)
                )
                draw3DSegment(cam, hub, rimTip, rimColor, 1.8f)
            }
            cam.project(hub.x, hub.y, hub.z)?.let { hp ->
                val sc = cam.projectScale(hub.x, hub.y, hub.z).coerceAtLeast(0.2f)
                drawCircle(rimColor, (2.0f * sc).coerceIn(1.5f, 5.5f), hp)
            }
        }
    }

    /** High-detail sculpted 3D Car Renderer with proper wheel visibility, sloped hood, stepped trunk, pillars, mirrors & lights. */
    private fun DrawScope.draw3DCar(
        cam: Camera,
        x: Float,
        z: Float,
        angleRad: Float,
        length: Float,
        width: Float,
        bodyStyle: CarBodyStyle,
        paintColor: Color,
        paintFinish: PaintFinish,
        carbonHood: Boolean,
        spoiler: SpoilerType,
        exhaustTipCount: Int,
        exhaustSideExit: Boolean,
        neonColor: Color?,
        wheelAngleRad: Float,
        braking: Boolean,
        reversing: Boolean,
        headlightsOn: Boolean,
        leftBlinker: Boolean,
        rightBlinker: Boolean,
        exhaustHeat: Float,
        isNight: Boolean,
        fogColor: Color,
        fogT: Float,
        isTofas: Boolean,
        stanceDrop: Float = 0.4f,
        fogLightsOn: Boolean = false,
        highBeamOn: Boolean = false,
        strobeOn: Boolean = false,
        strobePhase: Boolean = false,
        caliperColor: Color = Color(0xFFE53935),
        rimColor: Color = Color(0xFFCFD8DC)
    ) {
        val c = cos(angleRad)
        val s = sin(angleRad)
        val hl = length * 0.5f
        val hw = width * 0.5f

        // Grounded realistic wheel sizing & ride height
        val tireRadius = when (bodyStyle) {
            CarBodyStyle.HYPERCAR -> 8.2f
            CarBodyStyle.TOFAS_BOXY -> 7.6f
            else -> 8.0f
        }
        val tireWidth = 6.8f
        // Slight stance drop lowers the body onto the tires cleanly (never floating like a boat!)
        val ySkirt = (4.6f - stanceDrop * 1.9f).coerceIn(2.6f, 4.8f)
        val yBelt = when (bodyStyle) {
            CarBodyStyle.HYPERCAR -> ySkirt + 9.2f
            CarBodyStyle.TOFAS_BOXY -> ySkirt + 11.4f
            CarBodyStyle.WAGON -> ySkirt + 11.8f
            else -> ySkirt + 10.6f
        }
        val yNose = yBelt - (if (bodyStyle == CarBodyStyle.HYPERCAR) 3.2f else if (isTofas) 1.5f else 2.4f)
        val yTrunk = yBelt - (if (bodyStyle == CarBodyStyle.TOFAS_BOXY) 0.6f else 1.2f)
        val yRoof = when (bodyStyle) {
            CarBodyStyle.HYPERCAR -> yBelt + 8.6f
            CarBodyStyle.TOFAS_BOXY -> yBelt + 12.2f
            CarBodyStyle.WAGON -> yBelt + 11.4f
            else -> yBelt + 10.8f
        }

        // Body slightly inset laterally relative to tires so tires stand out visibly like a real car!
        val bhw = hw - 1.2f
        val wheelTrackZ = hw + 0.8f
        val frontAxleX = hl * 0.59f
        val rearAxleX = -hl * 0.58f

        fun pt(lx: Float, ly: Float, lz: Float) = Vec3(x + lx * c - lz * s, ly, z + lx * s + lz * c)

        // 1. Contact Ground Shadow + Subtle Neon Underglow
        val shPad = 3.5f
        drawPoly(
            cam.clipAndProject(arrayOf(pt(-hl - shPad, 0.25f, -hw - shPad), pt(hl + shPad, 0.25f, -hw - shPad), pt(hl + shPad, 0.25f, hw + shPad), pt(-hl - shPad, 0.25f, hw + shPad))),
            Color.Black.copy(alpha = if (isNight) 0.62f else 0.45f)
        )
        neonColor?.let { nc ->
            val np = 7f
            drawPoly(
                cam.clipAndProject(arrayOf(pt(-hl - np, 0.3f, -hw - np), pt(hl + np, 0.3f, -hw - np), pt(hl + np, 0.3f, hw + np), pt(-hl - np, 0.3f, hw + np))),
                nc.copy(alpha = if (isNight) 0.30f else 0.14f)
            )
        }

        // Helper to draw all 4 wheels ordered farthest-to-nearest
        data class WheelSlot(val wx: Float, val wz: Float, val steer: Float, val right: Boolean)
        val wheels = listOf(
            WheelSlot(frontAxleX, -wheelTrackZ, wheelAngleRad, false),
            WheelSlot(frontAxleX, wheelTrackZ, wheelAngleRad, true),
            WheelSlot(rearAxleX, -wheelTrackZ, 0f, false),
            WheelSlot(rearAxleX, wheelTrackZ, 0f, true)
        ).sortedByDescending { w ->
            val wp = pt(w.wx, tireRadius, w.wz)
            val dx = wp.x - cam.x; val dz = wp.z - cam.z
            dx * dx + dz * dz
        }

        // Determine which wheels are on the far side vs near side relative to camera
        val carMid = pt(0f, ySkirt + 5f, 0f)
        val camMidDistSq = (carMid.x - cam.x) * (carMid.x - cam.x) + (carMid.z - cam.z) * (carMid.z - cam.z)
        val (nearWheels, farWheels) = wheels.partition { w ->
            val wp = pt(w.wx, tireRadius, w.wz)
            val dSq = (wp.x - cam.x) * (wp.x - cam.x) + (wp.z - cam.z) * (wp.z - cam.z)
            dSq < camMidDistSq + 120f
        }

        // Draw far-side wheels behind chassis
        for (w in farWheels) {
            val wp = pt(w.wx, 0f, w.wz)
            draw3DWheel(cam, wp.x, wp.z, angleRad, w.steer, tireRadius, tireWidth, w.right, caliperColor, rimColor)
        }

        // 2. Sculpted 3D Car Body Colors
        val bodyBase = lerpC(paintColor, fogColor, fogT)
        val bodyTop = lerpC(lerpC(paintColor, Color.White, when (paintFinish) {
            PaintFinish.CHROME -> 0.48f
            PaintFinish.METALLIC -> 0.22f
            PaintFinish.MATTE -> 0.06f
        }), fogColor, fogT)
        val bodySideL = lerpC(lerpC(paintColor, Color.Black, 0.16f), fogColor, fogT)
        val bodySideR = lerpC(lerpC(paintColor, Color.Black, 0.24f), fogColor, fogT)
        val bodyRear = lerpC(lerpC(paintColor, Color.Black, 0.28f), fogColor, fogT)
        val bodyFront = lerpC(lerpC(paintColor, Color.Black, 0.08f), fogColor, fogT)
        val trimBlack = Color(0xFF161B23)

        // Longitudinal profile station X coordinates
        val cabFrontX = when (bodyStyle) {
            CarBodyStyle.HYPERCAR -> hl * 0.28f
            CarBodyStyle.TOFAS_BOXY -> hl * 0.22f
            else -> hl * 0.20f
        }
        val cabRearX = when (bodyStyle) {
            CarBodyStyle.WAGON -> -hl + 6f
            CarBodyStyle.TOFAS_BOXY -> -hl * 0.56f
            else -> -hl * 0.52f
        }
        val cabTopFrontX = cabFrontX - (if (isTofas) 10.5f else 15f)
        val cabTopRearX = cabRearX + (if (bodyStyle == CarBodyStyle.WAGON) 6.5f else if (isTofas) 9.5f else 14f)

        // Sculpted side-view beltline & bumper profile (NOT a boat slab!)
        val rearX = -hl
        val frontX = hl
        val yBumpR = ySkirt + 3.2f
        val yBumpF = ySkirt + 2.8f

        // Center body sides with dark wheel-well cutouts so tires look properly housed!
        val sideProfiles = listOf(
            Triple(-bhw, bodySideL, pt(0f, yBelt * 0.6f, -bhw)),
            Triple(bhw, bodySideR, pt(0f, yBelt * 0.6f, bhw))
        ).sortedByDescending { (_, _, fc) ->
            val dx = fc.x - cam.x; val dz = fc.z - cam.z; dx * dx + dz * dz
        }

        for ((sz, sideCol, _) in sideProfiles) {
            val sidePoly = arrayOf(
                pt(rearX, yBumpR, sz),
                pt(rearX, yTrunk, sz),
                pt(cabRearX, yBelt, sz),
                pt(cabFrontX, yBelt, sz),
                pt(frontX, yNose, sz),
                pt(frontX, yBumpF, sz),
                pt(frontAxleX + 10.5f, ySkirt, sz),
                pt(frontAxleX - 10.5f, ySkirt, sz),
                pt(rearAxleX + 10.5f, ySkirt, sz),
                pt(rearAxleX - 10.5f, ySkirt, sz)
            )
            drawPoly(cam.clipAndProject(sidePoly), sideCol, strokeColor = Color.Black.copy(alpha = 0.25f), strokeWidth = 0.9f)

            // Crisp dark wheel-well arch recesses behind both tires (clamped below beltline)
            val archTopY = minOf(tireRadius + 7.2f, yBelt - 0.8f)
            for (ax in listOf(rearAxleX, frontAxleX)) {
                val archPoly = arrayOf(
                    pt(ax - 9.8f, ySkirt - 0.3f, sz),
                    pt(ax - 8.2f, archTopY, sz),
                    pt(ax + 8.2f, archTopY, sz),
                    pt(ax + 9.8f, ySkirt - 0.3f, sz)
                )
                drawPoly(cam.clipAndProject(archPoly), Color(0xFF0D1015))
            }

            // Crisp black side door rub-strip molding (signature 90s Tofaş look!)
            if (isTofas) {
                draw3DSegment(cam, pt(rearAxleX + 11f, ySkirt + 4.8f, sz), pt(frontAxleX - 11f, ySkirt + 4.8f, sz), trimBlack, 2.2f)
            }
        }

        // Sloped Front Hood Deck
        val hoodDeck = arrayOf(
            pt(cabFrontX, yBelt, -bhw),
            pt(frontX, yNose, -bhw),
            pt(frontX, yNose, bhw),
            pt(cabFrontX, yBelt, bhw)
        )
        drawPoly(cam.clipAndProject(hoodDeck), if (carbonHood) Color(0xFF1A1E26) else bodyTop, strokeColor = Color.Black.copy(alpha = 0.2f), strokeWidth = 0.8f)

        // Rear Trunk Deck (cleanly visible step behind rear glass!)
        val trunkDeck = arrayOf(
            pt(rearX, yTrunk, -bhw),
            pt(cabRearX, yBelt, -bhw),
            pt(cabRearX, yBelt, bhw),
            pt(rearX, yTrunk, bhw)
        )
        drawPoly(cam.clipAndProject(trunkDeck), bodyTop, strokeColor = Color.Black.copy(alpha = 0.2f), strokeWidth = 0.8f)

        // Front & Rear Fascias
        val rearCenter = pt(rearX, ySkirt + 6f, 0f)
        val frontCenter = pt(frontX, ySkirt + 6f, 0f)
        val dRear = hypot(rearCenter.x - cam.x, rearCenter.z - cam.z)
        val dFront = hypot(frontCenter.x - cam.x, frontCenter.z - cam.z)

        // Draw rear face when visible
        if (dRear <= dFront + 45f) {
            // Painted rear fascia panel
            drawPoly(
                cam.clipAndProject(arrayOf(pt(rearX, yBumpR, -bhw), pt(rearX, yBumpR, bhw), pt(rearX, yTrunk, bhw), pt(rearX, yTrunk, -bhw))),
                bodyRear,
                strokeColor = Color.Black.copy(alpha = 0.28f),
                strokeWidth = 0.9f
            )
            // Classic black rear bumper / diffuser tucked cleanly between the rear tires
            drawPoly(
                cam.clipAndProject(arrayOf(pt(rearX - 1.1f, ySkirt + 0.6f, -bhw + 0.5f), pt(rearX - 1.1f, ySkirt + 0.6f, bhw - 0.5f), pt(rearX - 1.1f, yBumpR + 1.8f, bhw - 0.5f), pt(rearX - 1.1f, yBumpR + 1.8f, -bhw + 0.5f))),
                trimBlack
            )

            // Taillights & glowing brake lights
            val tlCol = if (braking) Color(0xFFFF1744) else Color(0xFFB71C1C)
            val tlW = if (isTofas) 10.5f else 9f
            for (side in listOf(-1f, 1f)) {
                val z0 = if (side < 0) -bhw + 1.5f else bhw - 1.5f - tlW
                val z1 = z0 + tlW
                val tPoly = cam.clipAndProject(arrayOf(pt(rearX - 0.3f, yTrunk - 5.2f, z0), pt(rearX - 0.3f, yTrunk - 5.2f, z1), pt(rearX - 0.3f, yTrunk - 1.2f, z1), pt(rearX - 0.3f, yTrunk - 1.2f, z0)))
                drawPoly(tPoly, tlCol, strokeColor = Color(0xFF420A0A), strokeWidth = 0.8f)
                if (braking && tPoly.isNotEmpty()) {
                    val mid = tPoly[0]
                    drawCircle(Color(0xFFFF1744).copy(alpha = 0.36f), 14f, mid)
                }
                if (reversing) {
                    val rw = pt(rearX - 0.5f, yTrunk - 3.2f, if (side < 0) z1 - 2.2f else z0 + 2.2f)
                    val rp = cam.project(rw.x, rw.y, rw.z)
                    if (rp != null) drawCircle(Color.White, 3.0f, rp)
                }
            }

            // TR License plate
            drawPoly(
                cam.clipAndProject(arrayOf(pt(rearX - 0.5f, yBumpR + 2.6f, -6.5f), pt(rearX - 0.5f, yBumpR + 2.6f, 6.5f), pt(rearX - 0.5f, yBumpR + 5.8f, 6.5f), pt(rearX - 0.5f, yBumpR + 5.8f, -6.5f))),
                Color(0xFFE8ECF2)
            )
            if (isTofas) {
                drawPoly(
                    cam.clipAndProject(arrayOf(pt(rearX - 0.6f, yBumpR + 2.6f, -6.5f), pt(rearX - 0.6f, yBumpR + 2.6f, -4.5f), pt(rearX - 0.6f, yBumpR + 5.8f, -4.5f), pt(rearX - 0.6f, yBumpR + 5.8f, -6.5f))),
                    Color(0xFF1565C0)
                )
            }

            // Bright Dörtlü & Turn-Signal Corner Lamps + Ground Amber Reflection Halos!
            val amber = Color(0xFFFFAB00)
            if (leftBlinker) {
                val lw = pt(rearX - 0.8f, yTrunk - 3f, -bhw + 2f)
                cam.project(lw.x, lw.y, lw.z)?.let { lp ->
                    drawCircle(amber.copy(alpha = 0.42f), 19f, lp)
                    drawCircle(Color(0xFFFFE57F), 6.2f, lp)
                }
                val lg = pt(rearX - 4f, 1.2f, -bhw - 2f)
                cam.project(lg.x, lg.y, lg.z)?.let { gp ->
                    drawCircle(amber.copy(alpha = 0.28f), 26f, gp)
                }
            }
            if (rightBlinker) {
                val rw = pt(rearX - 0.8f, yTrunk - 3f, bhw - 2f)
                cam.project(rw.x, rw.y, rw.z)?.let { rp ->
                    drawCircle(amber.copy(alpha = 0.42f), 19f, rp)
                    drawCircle(Color(0xFFFFE57F), 6.2f, rp)
                }
                val rg = pt(rearX - 4f, 1.2f, bhw + 2f)
                cam.project(rg.x, rg.y, rg.z)?.let { gp ->
                    drawCircle(amber.copy(alpha = 0.28f), 26f, gp)
                }
            }

            // Metallic Exhaust Pipes poking cleanly under rear bumper
            val tipCol = lerpC(Color(0xFFB0BEC5), Color(0xFFFF6D00), exhaustHeat * 0.85f)
            val offsets = when (exhaustTipCount) {
                1 -> listOf(bhw * 0.54f)
                2 -> listOf(-bhw * 0.50f, bhw * 0.50f)
                else -> listOf(-bhw * 0.60f, -bhw * 0.36f, bhw * 0.36f, bhw * 0.60f)
            }
            if (!exhaustSideExit) {
                for (lat in offsets) {
                    val ew = pt(rearX - 2.6f, ySkirt + 1.2f, lat)
                    val p = cam.project(ew.x, ew.y, ew.z)
                    val sc = cam.projectScale(ew.x, ew.y, ew.z)
                    if (p != null && sc > 0.1f) {
                        drawCircle(Color(0xFF37474F), (3.6f * sc).coerceIn(2f, 10f), p)
                        drawCircle(tipCol, (2.2f * sc).coerceIn(1.2f, 6f), p)
                    }
                }
            }
        }

        // Draw front face when visible
        if (dFront <= dRear + 45f) {
            drawPoly(
                cam.clipAndProject(arrayOf(pt(frontX, yBumpF, -bhw), pt(frontX, yBumpF, bhw), pt(frontX, yNose, bhw), pt(frontX, yNose, -bhw))),
                bodyFront
            )
            // Front lower bumper
            drawPoly(
                cam.clipAndProject(arrayOf(pt(frontX + 0.9f, ySkirt + 0.5f, -bhw + 0.5f), pt(frontX + 0.9f, ySkirt + 0.5f, bhw - 0.5f), pt(frontX + 0.9f, yBumpF + 1.6f, bhw - 0.5f), pt(frontX + 0.9f, yBumpF + 1.6f, -bhw + 0.5f))),
                trimBlack
            )
            // Grille
            drawPoly(
                cam.clipAndProject(arrayOf(pt(frontX + 0.4f, yBumpF + 2.2f, -bhw + 9f), pt(frontX + 0.4f, yBumpF + 2.2f, bhw - 9f), pt(frontX + 0.4f, yNose - 1.4f, bhw - 9f), pt(frontX + 0.4f, yNose - 1.4f, -bhw + 9f))),
                Color(0xFF10141B)
            )
            // Rectangular headlights + amber Tofaş corners + Yellow Fog Lamps + Selektör Flare + Grille Çakar!
            val hlColor = when {
                highBeamOn -> Color(0xFFFFFFFF)
                headlightsOn -> Color(0xFFFFFDE7)
                else -> Color(0xFFCFD8DC)
            }
            for (side in listOf(-1f, 1f)) {
                val z0 = if (side < 0) -bhw + 1.6f else bhw - 9.6f
                val z1 = z0 + 8f
                drawPoly(
                    cam.clipAndProject(arrayOf(pt(frontX + 0.5f, yNose - 4.8f, z0), pt(frontX + 0.5f, yNose - 4.8f, z1), pt(frontX + 0.5f, yNose - 1.4f, z1), pt(frontX + 0.5f, yNose - 1.4f, z0))),
                    hlColor
                )
                if (highBeamOn) {
                    val hwp = pt(frontX + 1.2f, yNose - 3.1f, (z0 + z1) * 0.5f)
                    cam.project(hwp.x, hwp.y, hwp.z)?.let { hp ->
                        drawCircle(Color(0xFF80D8FF).copy(alpha = 0.45f), 26f, hp)
                        drawCircle(Color.White, 10f, hp)
                    }
                }
                val az = if (side < 0) -bhw + 0.8f else bhw - 3.0f
                val sideBlinkOn = (side < 0 && leftBlinker) || (side > 0 && rightBlinker)
                if (isTofas || sideBlinkOn) {
                    drawPoly(
                        cam.clipAndProject(arrayOf(pt(frontX + 0.55f, yNose - 4.8f, az), pt(frontX + 0.55f, yNose - 4.8f, az + 2.2f), pt(frontX + 0.55f, yNose - 1.4f, az + 2.2f), pt(frontX + 0.55f, yNose - 1.4f, az))),
                        if (sideBlinkOn) Color(0xFFFFD54F) else Color(0xFFFF9800)
                    )
                }
                if (sideBlinkOn) {
                    val bw = pt(frontX + 1.0f, yNose - 3.0f, az + 1.1f)
                    cam.project(bw.x, bw.y, bw.z)?.let { bp ->
                        drawCircle(Color(0xFFFFAB00).copy(alpha = 0.45f), 19f, bp)
                        drawCircle(Color(0xFFFFE57F), 6.2f, bp)
                    }
                }
                // Classic Tofaş Yellow Lower-Bumper Fog Lights (Sarı Sis!)
                if (fogLightsOn) {
                    val fw = pt(frontX + 1.1f, ySkirt + 2.1f, side * (bhw - 6.5f))
                    cam.project(fw.x, fw.y, fw.z)?.let { fp ->
                        drawCircle(Color(0xFFFFD600).copy(alpha = 0.45f), 15f, fp)
                        drawCircle(Color(0xFFFFFF8D), 5.5f, fp)
                    }
                }
                // Front Grille Red/Blue Çakar Flashers
                if (strobeOn) {
                    val isLitSide = (side < 0 && strobePhase) || (side > 0 && !strobePhase)
                    if (isLitSide) {
                        val sw = pt(frontX + 0.9f, yNose - 3.2f, side * 4.5f)
                        val scCol = if (side < 0) Color(0xFFFF1744) else Color(0xFF00B0FF)
                        cam.project(sw.x, sw.y, sw.z)?.let { sp ->
                            drawCircle(scCol.copy(alpha = 0.55f), 20f, sp)
                            drawCircle(Color.White, 5f, sp)
                        }
                    }
                }
            }
        }

        // 3. Upper Cabin / Greenhouse with painted A/B/C Pillars + Roof
        val cabW = bhw - 1.8f
        val cabTopW = bhw - (if (isTofas) 4.4f else 5.8f)
        val g0 = pt(cabRearX, yBelt, -cabW); val g1 = pt(cabFrontX, yBelt, -cabW); val g2 = pt(cabFrontX, yBelt, cabW); val g3 = pt(cabRearX, yBelt, cabW)
        val g4 = pt(cabTopRearX, yRoof, -cabTopW); val g5 = pt(cabTopFrontX, yRoof, -cabTopW); val g6 = pt(cabTopFrontX, yRoof, cabTopW); val g7 = pt(cabTopRearX, yRoof, cabTopW)
        val glassCol = Color(0xFF131D2B).copy(alpha = 0.94f)
        val glassFaces = listOf(
            Triple(arrayOf(g0, g1, g5, g4), glassCol, pt((cabRearX + cabFrontX) * 0.5f, yBelt + 5f, -cabW)),
            Triple(arrayOf(g2, g3, g7, g6), glassCol, pt((cabRearX + cabFrontX) * 0.5f, yBelt + 5f, cabW)),
            Triple(arrayOf(g1, g2, g6, g5), lerpC(glassCol, Color(0xFF7CA7CC), 0.25f), pt(cabFrontX, yBelt + 5f, 0f)),
            Triple(arrayOf(g3, g0, g4, g7), lerpC(glassCol, Color(0xFF4F6C8A), 0.18f), pt(cabRearX, yBelt + 5f, 0f))
        ).sortedByDescending { (_, _, fc) ->
            val dx = fc.x - cam.x; val dz = fc.z - cam.z; dx * dx + dz * dz
        }
        for ((q, col, _) in glassFaces) {
            drawPoly(cam.clipAndProject(q), col, strokeColor = lerpC(bodyBase, Color.Black, 0.35f), strokeWidth = 1.6f)
        }
        // Roof panel
        drawPoly(cam.clipAndProject(arrayOf(g4, g5, g6, g7)), bodyTop, strokeColor = Color.Black.copy(alpha = 0.25f), strokeWidth = 1.0f)

        // Rooftop Çakar Red/Blue Strobe Lightbar when enabled!
        if (strobeOn) {
            val barX = (cabTopFrontX + cabTopRearX) * 0.5f + 2f
            val barY = yRoof + 0.6f
            val barW = cabTopW * 0.65f
            drawPoly(
                cam.clipAndProject(arrayOf(pt(barX - 3f, barY, -barW), pt(barX + 3f, barY, -barW), pt(barX + 3f, barY + 2.8f, barW), pt(barX - 3f, barY + 2.8f, barW))),
                Color(0xFF141820)
            )
            val leftStrobe = pt(barX, barY + 2.2f, -barW * 0.52f)
            val rightStrobe = pt(barX, barY + 2.2f, barW * 0.52f)
            val lCol = if (strobePhase) Color(0xFFFF1744) else Color(0xFF5A0A1A)
            val rCol = if (!strobePhase) Color(0xFF00B0FF) else Color(0xFF0A2E4D)
            cam.project(leftStrobe.x, leftStrobe.y, leftStrobe.z)?.let { lp ->
                if (strobePhase) drawCircle(Color(0xFFFF1744).copy(alpha = 0.48f), 26f, lp)
                drawCircle(if (strobePhase) Color.White else lCol, if (strobePhase) 6.5f else 3.8f, lp)
            }
            cam.project(rightStrobe.x, rightStrobe.y, rightStrobe.z)?.let { rp ->
                if (!strobePhase) drawCircle(Color(0xFF00B0FF).copy(alpha = 0.48f), 26f, rp)
                drawCircle(if (!strobePhase) Color.White else rCol, if (!strobePhase) 6.5f else 3.8f, rp)
            }
        }

        // Side Mirrors
        for (side in listOf(-1f, 1f)) {
            val mBase = pt(cabFrontX - 4f, yBelt + 1.5f, side * bhw)
            val mTip = pt(cabFrontX - 5f, yBelt + 1.8f, side * (bhw + 3.6f))
            draw3DSegment(cam, mBase, mTip, if (isTofas) trimBlack else bodyBase, 3.2f)
        }

        // 4. Spoiler / GT Wing
        when (spoiler) {
            SpoilerType.NONE -> Unit
            SpoilerType.LIP -> {
                drawPoly(
                    cam.clipAndProject(arrayOf(pt(rearX, yTrunk + 0.4f, -bhw + 2f), pt(rearX + 4.5f, yTrunk + 0.4f, -bhw + 2f), pt(rearX + 4.5f, yTrunk + 1.2f, bhw - 2f), pt(rearX, yTrunk + 1.2f, bhw - 2f))),
                    lerpC(bodyBase, Color.Black, 0.28f)
                )
            }
            SpoilerType.SPORT, SpoilerType.GT_WING -> {
                val wingH = if (spoiler == SpoilerType.GT_WING) yTrunk + 8.5f else yTrunk + 4.8f
                val wingW = if (spoiler == SpoilerType.GT_WING) hw + 1.5f else bhw - 0.5f
                draw3DSegment(cam, pt(rearX + 4f, yTrunk, -bhw * 0.48f), pt(rearX + 4f, wingH, -bhw * 0.48f), trimBlack, 2.8f)
                draw3DSegment(cam, pt(rearX + 4f, yTrunk, bhw * 0.48f), pt(rearX + 4f, wingH, bhw * 0.48f), trimBlack, 2.8f)
                drawPoly(
                    cam.clipAndProject(arrayOf(pt(rearX - 1.5f, wingH, -wingW), pt(rearX + 6.5f, wingH, -wingW), pt(rearX + 6.5f, wingH, wingW), pt(rearX - 1.5f, wingH, wingW))),
                    Color(0xFF181D26),
                    strokeColor = if (spoiler == SpoilerType.GT_WING) Color(0xFFFF6B1A) else Color.Black,
                    strokeWidth = 1.3f
                )
            }
        }

        // 5. FINALLY draw ALL NEAR-SIDE / REAR WHEELS IN FRONT OF the chassis so they are ALWAYS crystal clear!
        for (w in nearWheels) {
            val wp = pt(w.wx, 0f, w.wz)
            draw3DWheel(cam, wp.x, wp.z, angleRad, w.steer, tireRadius, tireWidth, w.right, caliperColor, rimColor)
        }
    }

    private fun DrawScope.drawPoly(
        pts: List<Offset>,
        fill: Color,
        strokeColor: Color? = null,
        strokeWidth: Float = 1f
    ) {
        if (pts.size < 3) return
        val path = sharedPolyPath
        path.reset()
        path.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
        path.close()
        drawPath(path, fill)
        if (strokeColor != null) {
            drawPath(path, strokeColor, style = Stroke(width = strokeWidth))
        }
    }

    private fun DrawScope.draw3DSegment(cam: Camera, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, color: Color, width: Float) {
        draw3DSegment(cam, Vec3(x1, y1, z1), Vec3(x2, y2, z2), color, width)
    }

    private fun DrawScope.draw3DSegment(cam: Camera, a: Vec3, b: Vec3, color: Color, width: Float) {
        var ca = cam.toCam(a.x, a.y, a.z)
        var cb = cam.toCam(b.x, b.y, b.z)
        if (ca.d < cam.nearPlane && cb.d < cam.nearPlane) return
        if (ca.d < cam.nearPlane) {
            val t = (cam.nearPlane - ca.d) / (cb.d - ca.d)
            ca = CamPt(ca.r + (cb.r - ca.r) * t, ca.u + (cb.u - ca.u) * t, cam.nearPlane)
        } else if (cb.d < cam.nearPlane) {
            val t = (cam.nearPlane - cb.d) / (ca.d - cb.d)
            cb = CamPt(cb.r + (ca.r - cb.r) * t, cb.u + (ca.u - cb.u) * t, cam.nearPlane)
        }
        val p1 = Offset(cam.halfW + (ca.r / ca.d) * cam.focal, cam.halfH - (ca.u / ca.d) * cam.focal)
        val p2 = Offset(cam.halfW + (cb.r / cb.d) * cam.focal, cam.halfH - (cb.u / cb.d) * cam.focal)
        drawLine(color, p1, p2, strokeWidth = width, cap = StrokeCap.Round)
    }

    private fun lerpC(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            a.red + (b.red - a.red) * f,
            a.green + (b.green - a.green) * f,
            a.blue + (b.blue - a.blue) * f,
            a.alpha + (b.alpha - a.alpha) * f
        )
    }
}
