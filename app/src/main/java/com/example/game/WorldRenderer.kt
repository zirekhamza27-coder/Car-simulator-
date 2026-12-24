package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.GameMode
import com.example.data.TimeOfDay
import com.example.data.WeatherMode
import com.example.game.CarRenderer.drawDetailedCar
import com.example.game.CarRenderer.drawSimpleCar
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object WorldRenderer {

    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 24f
    }

    fun DrawScope.renderWorld(
        level: LevelDef,
        car: PlayerCarState,
        spec: CarSpec,
        tuning: CarTuning,
        vfx: VfxEngine,
        timeOfDay: TimeOfDay,
        weather: WeatherMode,
        headlightsOn: Boolean,
        leftBlinker: Boolean,
        rightBlinker: Boolean,
        hazardLights: Boolean,
        parkingAligned: Boolean,
        parkingHoldProgress: Float,
        pulseTime: Float,
        cameraX: Float,
        cameraY: Float,
        cameraZoom: Float
    ) {
        val isNight = timeOfDay == TimeOfDay.NIGHT
        val isSunset = timeOfDay == TimeOfDay.SUNSET
        val blinkActive = ((pulseTime * 2.4f).toInt() % 2) == 0

        val baseGroundColor = when {
            level.mode == GameMode.FREE_ROAM && isNight -> Color(0xFF141B24)
            level.mode == GameMode.FREE_ROAM && isSunset -> Color(0xFF282B36)
            level.mode == GameMode.FREE_ROAM -> Color(0xFF2B3D32)
            isNight -> Color(0xFF11161F)
            isSunset -> Color(0xFF21242F)
            else -> Color(0xFF232830)
        }
        drawRect(color = baseGroundColor, size = size)

        val shakeAmp = vfx.shakeTrauma * vfx.shakeTrauma * 14f
        val shakeX = if (shakeAmp > 0.2f) (Random.nextFloat() * 2f - 1f) * shakeAmp else 0f
        val shakeY = if (shakeAmp > 0.2f) (Random.nextFloat() * 2f - 1f) * shakeAmp else 0f

        withTransform({
            translate(size.width * 0.5f + shakeX, size.height * 0.5f + shakeY)
            scale(cameraZoom, cameraZoom, pivot = Offset.Zero)
            translate(-cameraX, -cameraY)
        }) {
            // 1. World Asphalt Floor & Subtle Grid Texture
            val asphaltColor = when {
                isNight -> Color(0xFF151B24)
                isSunset -> Color(0xFF252834)
                else -> Color(0xFF2C323B)
            }
            if (level.mode == GameMode.FREE_ROAM) {
                drawRoads(level.roads, isNight, weather == WeatherMode.RAIN)
            } else {
                drawRect(
                    color = asphaltColor,
                    topLeft = Offset.Zero,
                    size = Size(level.worldWidth, level.worldHeight)
                )
                // Asphalt tile joints for speed sensation!
                val lineColor = Color.White.copy(alpha = if (isNight) 0.045f else 0.065f)
                var gx = 0f
                while (gx <= level.worldWidth) {
                    drawLine(lineColor, Offset(gx, 0f), Offset(gx, level.worldHeight), strokeWidth = 1.6f)
                    gx += 160f
                }
                var gy = 0f
                while (gy <= level.worldHeight) {
                    drawLine(lineColor, Offset(0f, gy), Offset(level.worldWidth, gy), strokeWidth = 1.6f)
                    gy += 160f
                }
            }

            // Wet asphalt puddle reflections in rain mode
            if (weather == WeatherMode.RAIN) {
                val pColor = Color(0xFF4FC3F7).copy(alpha = 0.09f)
                drawOval(pColor, Offset(level.spawnX - 240f, level.spawnY - 180f), Size(180f, 110f))
                drawOval(pColor, Offset(level.spawnX + 120f, level.spawnY - 360f), Size(210f, 130f))
                drawOval(pColor, Offset(level.spawnX - 80f, level.spawnY + 140f), Size(160f, 90f))
            }

            // 2. Painted Decorative Parking Bays
            for (bay in level.surfaceLines) {
                drawPaintedBay(bay, Color.White.copy(alpha = 0.25f))
            }

            // 3. Special Zones (Fuel, Drift Clip Zones, Speed Traps)
            for (fz in level.fuelZones) {
                val pulse = 0.85f + 0.15f * sin(pulseTime * 3.5f)
                drawCircle(
                    color = Color(0xFF00E676).copy(alpha = 0.18f * pulse),
                    radius = fz.radius,
                    center = Offset(fz.x, fz.y)
                )
                drawCircle(
                    color = Color(0xFF00E676).copy(alpha = 0.72f),
                    radius = fz.radius,
                    center = Offset(fz.x, fz.y),
                    style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))
                )
                labelPaint.color = android.graphics.Color.parseColor("#00E676")
                drawContext.canvas.nativeCanvas.drawText("BENZİN / NOS", fz.x, fz.y + 8f, labelPaint)
            }

            for (dz in level.driftZones) {
                val pulse = 0.82f + 0.18f * sin(pulseTime * 4f)
                drawCircle(
                    color = Color(0xFFFF6B1A).copy(alpha = 0.13f * pulse),
                    radius = dz.radius,
                    center = Offset(dz.x, dz.y)
                )
                drawCircle(
                    color = Color(0xFFFF6B1A).copy(alpha = 0.75f),
                    radius = dz.radius,
                    center = Offset(dz.x, dz.y),
                    style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f)))
                )
                labelPaint.color = android.graphics.Color.parseColor("#FF9248")
                drawContext.canvas.nativeCanvas.drawText(dz.label, dz.x, dz.y + 8f, labelPaint)
            }

            for (trap in level.speedTraps) {
                val activeColor = if (trap.cooldown > 0f) Color(0xFF00E676) else Color(0xFF00D4FF)
                drawRect(
                    color = activeColor.copy(alpha = 0.25f),
                    topLeft = Offset(trap.x - trap.width / 2f, trap.y - trap.height / 2f),
                    size = Size(trap.width, trap.height)
                )
                drawRect(
                    color = activeColor,
                    topLeft = Offset(trap.x - trap.width / 2f, trap.y - trap.height / 2f),
                    size = Size(trap.width, trap.height),
                    style = Stroke(width = 3f)
                )
            }

            // 4. Target Parking Bay (Glowing Pulsing Guides!)
            level.parkingSpot?.let { spot ->
                drawTargetParkingSpot(spot, parkingAligned, parkingHoldProgress, pulseTime)
                // Floating arrow pointing toward parking bay if far away
                val dist = hypot(spot.x - car.x, spot.y - car.y)
                if (dist > 140f) {
                    val dirAngle = kotlin.math.atan2(spot.y - car.y, spot.x - car.x)
                    val ax = car.x + cos(dirAngle) * 104f
                    val ay = car.y + sin(dirAngle) * 104f
                    withTransform({
                        translate(ax, ay)
                        rotate(Math.toDegrees(dirAngle.toDouble()).toFloat(), pivot = Offset.Zero)
                    }) {
                        val arrowPath = Path().apply {
                            moveTo(16f, 0f)
                            lineTo(-8f, -11f)
                            lineTo(-4f, 0f)
                            lineTo(-8f, 11f)
                            close()
                        }
                        drawPath(arrowPath, Color(0xFF00E676).copy(alpha = 0.85f))
                    }
                }
            }

            // 5. Persistent Tire Skid Marks
            for (s in vfx.skids) {
                drawLine(
                    color = Color(0xFF090B0E).copy(alpha = s.alpha),
                    start = Offset(s.x1, s.y1),
                    end = Offset(s.x2, s.y2),
                    strokeWidth = 6.8f,
                    cap = StrokeCap.Round
                )
            }

            // 6. Dynamic Exhaust Flame Ground Bounce Illumination!
            if (vfx.exhaustFlashIntensity > 0.04f) {
                val fc = Color(vfx.exhaustFlashColor)
                val rad = 115f + vfx.exhaustFlashIntensity * 95f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            fc.copy(alpha = (0.48f * vfx.exhaustFlashIntensity).coerceAtMost(0.68f)),
                            Color.Transparent
                        ),
                        center = Offset(vfx.exhaustFlashX, vfx.exhaustFlashY),
                        radius = rad
                    ),
                    radius = rad,
                    center = Offset(vfx.exhaustFlashX, vfx.exhaustFlashY)
                )
            }

            // 7. Tire & Exhaust Smoke (under flames)
            for (sm in vfx.smoke) {
                val t = (sm.life / sm.maxLife).coerceIn(0f, 1f)
                val c = if (sm.isDarkExhaust) Color(0xFF23262E) else Color(0xFFDCE4EF)
                drawCircle(
                    color = c.copy(alpha = (if (sm.isDarkExhaust) 0.42f else 0.36f) * t),
                    radius = sm.size,
                    center = Offset(sm.x, sm.y)
                )
            }

            // 8. Obstacles (Curbs, Parked Cars, Cones)
            for (obs in level.obstacles) {
                when (obs.type) {
                    ObstacleType.PARKED_CAR -> drawSimpleCar(obs.cx, obs.cy, obs.angle, obs.width, obs.height, obs.colorHex)
                    ObstacleType.CURB -> drawCurb(obs)
                    ObstacleType.CONE -> drawCone(obs)
                    else -> Unit
                }
            }

            // 9. AI Traffic Cars
            for (tc in level.trafficCars) {
                drawSimpleCar(
                    x = tc.x,
                    y = tc.y,
                    angleRad = tc.angle,
                    length = tc.length,
                    width = tc.width,
                    colorHex = tc.colorHex,
                    braking = tc.braking,
                    headlightsOn = isNight || isSunset
                )
            }

            // 10. Shockwave Rings behind exhaust
            for (r in vfx.shockwaves) {
                val t = (r.life / r.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(r.colorHex).copy(alpha = 0.72f * t),
                    radius = r.radius,
                    center = Offset(r.x, r.y),
                    style = Stroke(width = 5f * t + 1f)
                )
            }

            // 11. Player Car (Ultra-detailed!)
            drawDetailedCar(
                x = car.x,
                y = car.y,
                angleRad = car.angle,
                spec = spec,
                tuning = tuning,
                wheelAngleRad = car.wheelAngle,
                braking = car.brakingVisual,
                reversing = car.reversingVisual,
                headlightsOn = headlightsOn,
                leftBlinkerOn = blinkActive && (leftBlinker || hazardLights),
                rightBlinkerOn = blinkActive && (rightBlinker || hazardLights),
                exhaustHeat = car.exhaustHeat,
                isNight = isNight
            )

            // 12. EXAGGERATED Exhaust Flames (Multi-layer Core + Mid + Outer + Mach Diamonds!)
            drawExhaustFlames(vfx)

            // 13. Hot Ember & Collision Sparks
            for (sp in vfx.sparks) {
                val t = (sp.life / sp.maxLife).coerceIn(0f, 1f)
                drawLine(
                    color = Color(sp.colorHex).copy(alpha = t),
                    start = Offset(sp.x, sp.y),
                    end = Offset(sp.x - sp.vx * 0.032f, sp.y - sp.vy * 0.032f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
            }

            // 14. Elevated Obstacles (Walls, 2.5D Buildings, Trees, Street Lamps)
            for (obs in level.obstacles) {
                when (obs.type) {
                    ObstacleType.WALL -> drawWall(obs, isNight)
                    ObstacleType.BUILDING -> drawBuilding(obs, isNight)
                    ObstacleType.TREE -> drawTree(obs)
                    ObstacleType.LAMP_POST -> drawLamp(obs, isNight || isSunset)
                    else -> Unit
                }
            }

            // 15. World-space Floating Score / Cash Popups
            for (p in vfx.popups) {
                val t = (p.life / p.maxLife).coerceIn(0f, 1f)
                popupPaint.textSize = 26f + (1f - t) * 8f
                popupPaint.color = p.colorHex.toInt()
                popupPaint.alpha = (t * 255).toInt().coerceIn(0, 255)
                drawContext.canvas.nativeCanvas.drawText(p.text, p.x, p.y, popupPaint)
            }
        }

        // 16. Atmospheric Time-of-Day Color Grading Vignette
        if (isSunset) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFF6E40).copy(alpha = 0.14f), Color.Transparent, Color(0xFF4A148C).copy(alpha = 0.16f))
                ),
                size = size
            )
        } else if (isNight) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFF05080D).copy(alpha = 0.48f)),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = maxOf(size.width, size.height) * 0.72f
                ),
                size = size
            )
        }

        // 17. Diagonal Rain Overlay
        if (weather == WeatherMode.RAIN) {
            val rColor = Color(0xFFB3E5FC).copy(alpha = 0.38f)
            for (d in vfx.rain) {
                val sx = d.x * size.width
                val sy = d.y * size.height
                drawLine(
                    color = rColor,
                    start = Offset(sx, sy),
                    end = Offset(sx - d.len * 0.25f, sy + d.len),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    fun DrawScope.drawExhaustFlames(vfx: VfxEngine) {
        for (f in vfx.flames) {
            val t = (f.life / f.maxLife).coerceIn(0f, 1f)
            val angDeg = Math.toDegrees(f.angle.toDouble()).toFloat()
            withTransform({
                translate(f.x, f.y)
                rotate(angDeg, pivot = Offset.Zero)
            }) {
                val len = f.size * (if (f.isMachDiamond) 2.5f else 2.1f)
                val wid = f.size * 0.78f

                // Outer flame bloom
                drawOval(
                    color = Color(f.outerColor).copy(alpha = 0.65f * t),
                    topLeft = Offset(-len * 0.3f, -wid * 0.7f),
                    size = Size(len * 1.3f, wid * 1.4f)
                )
                // Mid intense tongue
                drawOval(
                    color = Color(f.midColor).copy(alpha = 0.88f * t),
                    topLeft = Offset(-len * 0.2f, -wid * 0.45f),
                    size = Size(len, wid * 0.9f)
                )
                // Blinding hot core
                drawOval(
                    color = Color(f.coreColor).copy(alpha = 0.95f * t),
                    topLeft = Offset(-len * 0.1f, -wid * 0.24f),
                    size = Size(len * 0.56f, wid * 0.48f)
                )
            }
        }
    }

    private fun DrawScope.drawRoads(roads: List<RoadStrip>, isNight: Boolean, wet: Boolean) {
        val roadColor = when {
            isNight -> Color(0xFF171D26)
            wet -> Color(0xFF212832)
            else -> Color(0xFF2A303A)
        }
        val lineCol = Color(0xFFFFD54F).copy(alpha = 0.62f)
        for (r in roads) {
            drawRect(
                color = Color(0xFF3E4A5C),
                topLeft = Offset(r.x - r.width / 2f - 10f, r.y - r.height / 2f - 10f),
                size = Size(r.width + 20f, r.height + 20f)
            )
            drawRect(
                color = roadColor,
                topLeft = Offset(r.x - r.width / 2f, r.y - r.height / 2f),
                size = Size(r.width, r.height)
            )
        }
        // Center dashed lines
        for (r in roads) {
            if (r.horizontal) {
                drawLine(
                    color = lineCol,
                    start = Offset(r.x - r.width / 2f, r.y),
                    end = Offset(r.x + r.width / 2f, r.y),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(34f, 28f))
                )
            } else {
                drawLine(
                    color = lineCol,
                    start = Offset(r.x, r.y - r.height / 2f),
                    end = Offset(r.x, r.y + r.height / 2f),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(34f, 28f))
                )
            }
        }
    }

    private fun DrawScope.drawPaintedBay(bay: ParkingSpot, color: Color) {
        withTransform({
            translate(bay.x, bay.y)
            rotate(Math.toDegrees(bay.angle.toDouble()).toFloat(), pivot = Offset.Zero)
        }) {
            drawRect(
                color = color,
                topLeft = Offset(-bay.length / 2f, -bay.width / 2f),
                size = Size(bay.length, bay.width),
                style = Stroke(width = 3.5f)
            )
        }
    }

    private fun DrawScope.drawTargetParkingSpot(
        spot: ParkingSpot,
        aligned: Boolean,
        holdProgress: Float,
        pulseTime: Float
    ) {
        val pulse = 0.6f + 0.4f * sin(pulseTime * 4.5f)
        val c = if (aligned) Color(0xFF00E676) else Color(0xFFFFC400)
        withTransform({
            translate(spot.x, spot.y)
            rotate(Math.toDegrees(spot.angle.toDouble()).toFloat(), pivot = Offset.Zero)
        }) {
            // Floor glow
            drawRoundRect(
                color = c.copy(alpha = if (aligned) 0.30f else 0.14f * pulse),
                topLeft = Offset(-spot.length / 2f, -spot.width / 2f),
                size = Size(spot.length, spot.width),
                cornerRadius = CornerRadius(8f, 8f)
            )
            // Outer border
            drawRoundRect(
                color = c.copy(alpha = 0.92f),
                topLeft = Offset(-spot.length / 2f, -spot.width / 2f),
                size = Size(spot.length, spot.width),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(width = 5f)
            )
            // Hold progress inner bar filling as player stops inside!
            if (holdProgress > 0.01f) {
                drawRoundRect(
                    color = Color(0xFF00E676).copy(alpha = 0.45f),
                    topLeft = Offset(-spot.length / 2f + 4f, -spot.width / 2f + 4f),
                    size = Size((spot.length - 8f) * holdProgress.coerceIn(0f, 1f), spot.width - 8f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
            }
            // Directional 'P' / chevron guide arrows showing facing direction
            val chevronColor = c.copy(alpha = 0.72f * pulse)
            for (cx in listOf(-24f, 0f, 24f)) {
                drawLine(chevronColor, Offset(cx - 10f, -16f), Offset(cx + 6f, 0f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(chevronColor, Offset(cx - 10f, 16f), Offset(cx + 6f, 0f), strokeWidth = 5f, cap = StrokeCap.Round)
            }
        }
    }

    private fun DrawScope.drawWall(obs: WorldObstacle, isNight: Boolean) {
        drawRect(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(obs.cx - obs.width / 2f + 6f, obs.cy - obs.height / 2f + 8f),
            size = Size(obs.width, obs.height)
        )
        drawRect(
            color = Color(obs.colorHex),
            topLeft = Offset(obs.cx - obs.width / 2f, obs.cy - obs.height / 2f),
            size = Size(obs.width, obs.height)
        )
        drawRect(
            color = if (isNight) Color(0xFF475569) else Color(0xFF64748B),
            topLeft = Offset(obs.cx - obs.width / 2f, obs.cy - obs.height / 2f),
            size = Size(obs.width, obs.height),
            style = Stroke(width = 2.5f)
        )
    }

    private fun DrawScope.drawCurb(obs: WorldObstacle) {
        drawRoundRect(
            color = Color(obs.colorHex),
            topLeft = Offset(obs.cx - obs.width / 2f, obs.cy - obs.height / 2f),
            size = Size(obs.width, obs.height),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Yellow/black safety stripes
        drawRoundRect(
            color = Color(0xFFFFC400).copy(alpha = 0.55f),
            topLeft = Offset(obs.cx - obs.width / 2f, obs.cy - obs.height / 2f),
            size = Size(obs.width, obs.height),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 22f)))
        )
    }

    private fun DrawScope.drawBuilding(obs: WorldObstacle, isNight: Boolean) {
        val ext = obs.heightExtrude
        // Deep cast shadow
        drawRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(obs.cx - obs.width / 2f + ext * 0.7f, obs.cy - obs.height / 2f + ext * 0.9f),
            size = Size(obs.width, obs.height)
        )
        // Extruded roof offset upward-left for 2.5D depth
        drawRect(
            color = Color(obs.colorHex),
            topLeft = Offset(obs.cx - obs.width / 2f, obs.cy - obs.height / 2f),
            size = Size(obs.width, obs.height)
        )
        // Rooftop parapet trim
        drawRect(
            color = if (isNight) Color(0xFF475569) else Color(0xFF6B7B93),
            topLeft = Offset(obs.cx - obs.width / 2f + 10f, obs.cy - obs.height / 2f + 10f),
            size = Size((obs.width - 20f).coerceAtLeast(10f), (obs.height - 20f).coerceAtLeast(10f)),
            style = Stroke(width = 4f)
        )
        // Warm glowing rooftop AC unit / window detail
        if (obs.width > 160f && obs.height > 140f) {
            drawRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(obs.cx - 38f, obs.cy - 26f),
                size = Size(76f, 52f)
            )
            drawRect(
                color = if (isNight) Color(0xFF00D4FF).copy(alpha = 0.3f) else Color(0xFF334155),
                topLeft = Offset(obs.cx - 38f, obs.cy - 26f),
                size = Size(76f, 52f),
                style = Stroke(width = 2f)
            )
        }
    }

    private fun DrawScope.drawCone(obs: WorldObstacle) {
        drawCircle(Color.Black.copy(alpha = 0.4f), radius = 11f, center = Offset(obs.cx + 3f, obs.cy + 4f))
        drawCircle(Color(0xFFFF6D00), radius = 9.5f, center = Offset(obs.cx, obs.cy))
        drawCircle(Color.White, radius = 5.5f, center = Offset(obs.cx, obs.cy))
        drawCircle(Color(0xFFFF6D00), radius = 2.8f, center = Offset(obs.cx, obs.cy))
    }

    private fun DrawScope.drawTree(obs: WorldObstacle) {
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = 32f, center = Offset(obs.cx + 8f, obs.cy + 10f))
        drawCircle(Color(0xFF1B5E20), radius = 30f, center = Offset(obs.cx, obs.cy))
        drawCircle(Color(0xFF2E7D32), radius = 23f, center = Offset(obs.cx - 4f, obs.cy - 5f))
        drawCircle(Color(0xFF43A047), radius = 12f, center = Offset(obs.cx - 9f, obs.cy - 9f))
    }

    private fun DrawScope.drawLamp(obs: WorldObstacle, lit: Boolean) {
        if (lit) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFD54F).copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(obs.cx, obs.cy),
                    radius = 160f
                ),
                radius = 160f,
                center = Offset(obs.cx, obs.cy)
            )
        }
        drawCircle(Color(0xFF334155), radius = 6f, center = Offset(obs.cx, obs.cy))
        drawCircle(if (lit) Color(0xFFFFF59D) else Color(0xFF90A4AE), radius = 3.5f, center = Offset(obs.cx, obs.cy))
    }

    fun DrawScope.drawMinimap(
        level: LevelDef,
        car: PlayerCarState,
        activeCheckpoint: Pair<Float, Float>? = null,
        footState: PlayerFootState? = null
    ) {
        val mw = size.width
        val mh = size.height
        val sx = mw / level.worldWidth
        val sy = mh / level.worldHeight

        drawRoundRect(
            color = Color(0xFF0A0F17).copy(alpha = 0.86f),
            size = size,
            cornerRadius = CornerRadius(12f, 12f)
        )

        // Water Zones (Fırat Nehri & Karapınar Gölü)
        for (wz in level.waterZones) {
            drawRect(
                color = Color(0xFF1976D2).copy(alpha = 0.82f),
                topLeft = Offset((wz.x - wz.width / 2f) * sx, (wz.y - wz.height / 2f) * sy),
                size = Size((wz.width * sx).coerceAtLeast(3f), (wz.height * sy).coerceAtLeast(3f))
            )
        }

        // Roads
        for (r in level.roads) {
            drawRect(
                color = Color(0xFF3E4C63),
                topLeft = Offset((r.x - r.width / 2f) * sx, (r.y - r.height / 2f) * sy),
                size = Size(r.width * sx, r.height * sy)
            )
        }

        // Obstacles
        for (obs in level.obstacles) {
            if (obs.type == ObstacleType.BUILDING || obs.type == ObstacleType.WALL) {
                val col = if (obs.landmarkKind != null) Color(0xFFC9B08A).copy(alpha = 0.85f) else Color(0xFF475569).copy(alpha = 0.72f)
                drawRect(
                    color = col,
                    topLeft = Offset((obs.cx - obs.width / 2f) * sx, (obs.cy - obs.height / 2f) * sy),
                    size = Size((obs.width * sx).coerceAtLeast(2f), (obs.height * sy).coerceAtLeast(2f))
                )
            }
        }

        // Fuel & Drift zones
        for (fz in level.fuelZones) {
            drawCircle(Color(0xFF00E676).copy(alpha = 0.7f), radius = 3.6f, center = Offset(fz.x * sx, fz.y * sy))
        }
        for (dz in level.driftZones) {
            drawCircle(Color(0xFFFF6B1A).copy(alpha = 0.55f), radius = 4f, center = Offset(dz.x * sx, dz.y * sy), style = Stroke(1.4f))
        }

        // Target parking spot
        level.parkingSpot?.let { sp ->
            drawCircle(Color(0xFF00E676), radius = 6f, center = Offset(sp.x * sx, sp.y * sy))
        }

        // Active mission checkpoint marker
        activeCheckpoint?.let { (cpx, cpy) ->
            drawCircle(Color(0xFF00E5FF), radius = 6.5f, center = Offset(cpx * sx, cpy * sy))
            drawCircle(Color(0xFFFFD54F), radius = 3.2f, center = Offset(cpx * sx, cpy * sy))
        }

        // Traffic dots
        for (tc in level.trafficCars) {
            drawCircle(Color(0xFFFFC400).copy(alpha = 0.8f), radius = 2.4f, center = Offset(tc.x * sx, tc.y * sy))
        }

        // Player car marker
        val px = car.x * sx
        val py = car.y * sy
        drawCircle(if (footState?.onFoot == true) Color(0xFFFFAB00) else Color(0xFFFF6B1A), radius = 5f, center = Offset(px, py))
        drawLine(
            Color.White,
            Offset(px, py),
            Offset(px + cos(car.angle) * 10f, py + sin(car.angle) * 10f),
            strokeWidth = 2.2f
        )

        // Walking player marker when outside the car
        if (footState != null && footState.onFoot) {
            val fx = footState.x * sx
            val fy = footState.y * sy
            drawCircle(Color(0xFF00E5FF), radius = 4.6f, center = Offset(fx, fy))
            drawCircle(Color.White, radius = 4.6f, center = Offset(fx, fy), style = Stroke(1.3f))
        }

        drawRoundRect(
            color = Color(0xFF475C7A),
            size = size,
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = 2.2f)
        )
    }

    /** Large interactive map renderer showing full Yavuzeli streets, Fırat Nehri, Karapınar Gölü, and landmark names. */
    fun DrawScope.drawFullMap(
        level: LevelDef,
        car: PlayerCarState,
        activeCheckpoint: Pair<Float, Float>? = null,
        footState: PlayerFootState? = null
    ) {
        val mw = size.width
        val mh = size.height
        val sx = mw / level.worldWidth
        val sy = mh / level.worldHeight

        drawRoundRect(
            color = Color(0xFF141E24),
            size = size,
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Subtle green terrain tint for Yavuzeli countryside
        drawRoundRect(
            color = Color(0xFF1E3225).copy(alpha = 0.65f),
            size = size,
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Water zones (Fırat Nehri & Karapınar Gölü)
        val waterTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#B3E5FC")
            textSize = (mw * 0.030f).coerceIn(11f, 20f)
        }
        for (wz in level.waterZones) {
            drawRoundRect(
                color = Color(0xFF1565C0).copy(alpha = 0.85f),
                topLeft = Offset((wz.x - wz.width / 2f) * sx, (wz.y - wz.height / 2f) * sy),
                size = Size(wz.width * sx, wz.height * sy),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                wz.label,
                wz.x * sx,
                wz.y * sy,
                waterTextPaint
            )
        }

        // Roads
        val roadLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = android.graphics.Color.parseColor("#CFD8DC")
            textSize = (mw * 0.025f).coerceIn(9f, 16f)
        }
        for (r in level.roads) {
            drawRect(
                color = Color(0xFF334155),
                topLeft = Offset((r.x - r.width / 2f) * sx, (r.y - r.height / 2f) * sy),
                size = Size(r.width * sx, r.height * sy)
            )
            if (r.horizontal) {
                drawLine(
                    Color(0xFFFFD54F).copy(alpha = 0.55f),
                    Offset((r.x - r.width / 2f) * sx, r.y * sy),
                    Offset((r.x + r.width / 2f) * sx, r.y * sy),
                    strokeWidth = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            } else {
                drawLine(
                    Color(0xFFFFD54F).copy(alpha = 0.55f),
                    Offset(r.x * sx, (r.y - r.height / 2f) * sy),
                    Offset(r.x * sx, (r.y + r.height / 2f) * sy),
                    strokeWidth = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }
        }
        // Draw road names cleanly
        for (r in level.roads) {
            if (r.label.isNotEmpty() && r.horizontal) {
                drawContext.canvas.nativeCanvas.drawText(r.label, r.x * sx * 0.62f, r.y * sy - 10f, roadLabelPaint)
            }
        }

        // Buildings & Landmarks blocks
        for (obs in level.obstacles) {
            if (obs.type == ObstacleType.BUILDING) {
                val col = when (obs.landmarkKind) {
                    "CLOCK_TOWER" -> Color(0xFFFFC400)
                    "MOSQUE" -> Color(0xFFE6DEC8)
                    "RUMKALE", "GAZIANTEP_CASTLE" -> Color(0xFFD7A86E)
                    "GOV_HALL" -> Color(0xFFD9C5A3)
                    "STADIUM" -> Color(0xFFE53935)
                    else -> Color(0xFF475569).copy(alpha = 0.85f)
                }
                drawRect(
                    color = col,
                    topLeft = Offset((obs.cx - obs.width / 2f) * sx, (obs.cy - obs.height / 2f) * sy),
                    size = Size((obs.width * sx).coerceAtLeast(4f), (obs.height * sy).coerceAtLeast(4f))
                )
            } else if (obs.type == ObstacleType.TREE) {
                drawCircle(Color(0xFF43A047).copy(alpha = 0.72f), radius = 3.6f, center = Offset(obs.cx * sx, obs.cy * sy))
            }
        }

        // Drift & Fuel zones
        for (fz in level.fuelZones) {
            drawCircle(Color(0xFF00E676).copy(alpha = 0.3f), radius = fz.radius * sx, center = Offset(fz.x * sx, fz.y * sy))
            drawCircle(Color(0xFF00E676), radius = fz.radius * sx, center = Offset(fz.x * sx, fz.y * sy), style = Stroke(2f))
        }
        for (dz in level.driftZones) {
            drawCircle(Color(0xFFFF6B1A).copy(alpha = 0.24f), radius = dz.radius * sx, center = Offset(dz.x * sx, dz.y * sy))
            drawCircle(Color(0xFFFF6B1A), radius = dz.radius * sx, center = Offset(dz.x * sx, dz.y * sy), style = Stroke(2f))
        }

        // Speed traps
        for (trap in level.speedTraps) {
            drawCircle(Color(0xFF00D4FF), radius = 4f, center = Offset(trap.x * sx, trap.y * sy))
        }

        // Traffic & NPC dots
        for (tc in level.trafficCars) {
            drawCircle(Color(0xFFFFC400), radius = 3.5f, center = Offset(tc.x * sx, tc.y * sy))
        }
        for (npc in level.npcs) {
            drawCircle(Color(0xFFECEFF1).copy(alpha = 0.7f), radius = 2.0f, center = Offset(npc.x * sx, npc.y * sy))
        }

        // Landmark labels
        val lmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = (mw * 0.028f).coerceIn(10f, 17f)
        }
        val lmShadow = Paint(lmPaint).apply {
            color = android.graphics.Color.BLACK
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        for (lm in level.landmarks) {
            val lx = lm.x * sx
            val ly = lm.y * sy
            drawCircle(Color(lm.colorHex), radius = 5.5f, center = Offset(lx, ly))
            drawCircle(Color.White, radius = 5.5f, center = Offset(lx, ly), style = Stroke(1.3f))
            drawContext.canvas.nativeCanvas.drawText(lm.name, lx, ly - 9f, lmShadow)
            lmPaint.color = lm.colorHex.toInt()
            drawContext.canvas.nativeCanvas.drawText(lm.name, lx, ly - 9f, lmPaint)
        }

        // Parking target if in Parking Mode
        level.parkingSpot?.let { sp ->
            drawCircle(Color(0xFF00E676), radius = 9f, center = Offset(sp.x * sx, sp.y * sy))
        }

        // Active mission checkpoint target
        activeCheckpoint?.let { (cpx, cpy) ->
            drawCircle(Color(0xFF00E5FF).copy(alpha = 0.45f), radius = 14f, center = Offset(cpx * sx, cpy * sy))
            drawCircle(Color(0xFF00E5FF), radius = 8f, center = Offset(cpx * sx, cpy * sy))
            drawCircle(Color(0xFFFFD54F), radius = 4f, center = Offset(cpx * sx, cpy * sy))
        }

        // Player arrow
        val px = car.x * sx
        val py = car.y * sy
        withTransform({
            translate(px, py)
            rotate(Math.toDegrees(car.angle.toDouble()).toFloat(), pivot = Offset.Zero)
        }) {
            val arrow = Path().apply {
                moveTo(11f, 0f)
                lineTo(-7f, -7f)
                lineTo(-4f, 0f)
                lineTo(-7f, 7f)
                close()
            }
            drawPath(arrow, Color(0xFFFF6B1A))
            drawPath(arrow, Color.White, style = Stroke(1.8f))
        }

        // Walking player marker when outside the car
        if (footState != null && footState.onFoot) {
            val fx = footState.x * sx
            val fy = footState.y * sy
            drawCircle(Color(0xFF00E5FF), radius = 6.5f, center = Offset(fx, fy))
            drawCircle(Color.White, radius = 6.5f, center = Offset(fx, fy), style = Stroke(1.6f))
        }

        drawRoundRect(
            color = Color(0xFF475C7A),
            size = size,
            cornerRadius = CornerRadius(16f, 16f),
            style = Stroke(width = 2.5f)
        )
    }
}
