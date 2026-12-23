package com.example.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.data.CarBodyStyle
import com.example.data.CarSpec
import com.example.data.CarTuning
import com.example.data.PaintFinish
import com.example.data.SpoilerType
import kotlin.math.cos
import kotlin.math.sin

object CarRenderer {

    /**
     * Renders a richly detailed 2.5D top-down vehicle in local coordinates centered at (x, y)
     * pointing along angle (0 rad = right / +X).
     */
    fun DrawScope.drawDetailedCar(
        x: Float,
        y: Float,
        angleRad: Float,
        spec: CarSpec,
        tuning: CarTuning,
        wheelAngleRad: Float = 0f,
        braking: Boolean = false,
        reversing: Boolean = false,
        headlightsOn: Boolean = true,
        leftBlinkerOn: Boolean = false,
        rightBlinkerOn: Boolean = false,
        exhaustHeat: Float = 0f,
        isNight: Boolean = false,
        shadowOffsetX: Float = 5f,
        shadowOffsetY: Float = 7f
    ) {
        val len = spec.length
        val wid = spec.width
        val halfL = len * 0.5f
        val halfW = wid * 0.5f
        val bodyRadius = when (spec.bodyStyle) {
            CarBodyStyle.TOFAS_BOXY -> 5f // Iconic sharp 90s boxy corners!
            CarBodyStyle.SEDAN -> 9f
            CarBodyStyle.WAGON -> 8f
            CarBodyStyle.JDM_COUPE -> 11f
            CarBodyStyle.DRIFT_WIDEBODY -> 10f
            CarBodyStyle.GT_LONGHOOD -> 13f
            CarBodyStyle.HYPERCAR -> 14f
        }

        val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()

        withTransform({
            translate(x, y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            // 1. Dynamic Neon Underglow Bloom
            if (tuning.hasNeon) {
                val glowAlpha = if (isNight) 0.52f else 0.24f
                val nc = tuning.neonColor
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(nc.copy(alpha = glowAlpha), nc.copy(alpha = 0f)),
                        center = Offset.Zero,
                        radius = len * 0.78f
                    ),
                    topLeft = Offset(-halfL - 22f, -halfW - 22f),
                    size = Size(len + 44f, wid + 44f),
                    cornerRadius = CornerRadius(24f, 24f)
                )
                // Crisp side neon tubes
                drawLine(
                    color = nc.copy(alpha = glowAlpha + 0.25f),
                    start = Offset(-halfL * 0.55f, -halfW - 1.5f),
                    end = Offset(halfL * 0.55f, -halfW - 1.5f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = nc.copy(alpha = glowAlpha + 0.25f),
                    start = Offset(-halfL * 0.55f, halfW + 1.5f),
                    end = Offset(halfL * 0.55f, halfW + 1.5f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }

            // 2. Soft Ground Drop Shadow (tighter when slammed / basık!)
            val stanceFactor = 1f - tuning.stanceDrop * 0.45f
            drawRoundRect(
                color = Color.Black.copy(alpha = if (isNight) 0.58f else 0.44f),
                topLeft = Offset(-halfL + shadowOffsetX * stanceFactor, -halfW + shadowOffsetY * stanceFactor),
                size = Size(len + 2f, wid + 2f),
                cornerRadius = CornerRadius(bodyRadius + 2f, bodyRadius + 2f)
            )

            // 3. Exhaust Pipes (drawn peeking out before body edges so tips glow clearly!)
            drawExhaustTips(halfL, halfW, tuning, exhaustHeat)

            // 4. Wheels (offset widens slightly with stance drop & widebody)
            val stanceOut = tuning.stanceDrop * 2.4f
            val frontWheelX = halfL * 0.56f
            val rearWheelX = -halfL * 0.56f
            val wheelY = halfW + stanceOut * 0.35f - 1.5f
            val wLen = 19f
            val wWid = 7.5f
            val wheelAngleDeg = Math.toDegrees(wheelAngleRad.toDouble()).toFloat()

            // Rear wheels
            drawWheel(-rearWheelX * -1f, -wheelY, wLen, wWid, 0f, tuning.caliperColor)
            drawWheel(-rearWheelX * -1f, wheelY, wLen, wWid, 0f, tuning.caliperColor)
            // Steerable front wheels
            drawWheel(frontWheelX, -wheelY, wLen, wWid, wheelAngleDeg, tuning.caliperColor)
            drawWheel(frontWheelX, wheelY, wLen, wWid, wheelAngleDeg, tuning.caliperColor)

            // 5. Headlight Volumetric Cones (night/sunset strong glow)
            if (headlightsOn) {
                val coneAlpha = if (isNight) 0.34f else 0.11f
                val coneLen = if (isNight) 260f else 115f
                val coneSpread = if (isNight) 88f else 44f
                for (side in listOf(-1f, 1f)) {
                    val path = Path().apply {
                        moveTo(halfL - 2f, side * halfW * 0.58f)
                        lineTo(halfL + coneLen, side * (halfW * 0.58f + coneSpread))
                        lineTo(halfL + coneLen, side * (halfW * 0.58f - coneSpread * 0.42f))
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFFF8E1).copy(alpha = coneAlpha), Color.Transparent),
                            startX = halfL,
                            endX = halfL + coneLen
                        )
                    )
                }
            }

            // 6. Main Body Silhouette with Metallic / Matte / Chrome Shading
            val baseColor = tuning.paintColor
            val highlightColor = when (tuning.paintFinish) {
                PaintFinish.MATTE -> lerpColor(baseColor, Color.White, 0.08f)
                PaintFinish.METALLIC -> lerpColor(baseColor, Color.White, 0.28f)
                PaintFinish.CHROME -> lerpColor(baseColor, Color.White, 0.58f)
            }
            val shadowColor = when (tuning.paintFinish) {
                PaintFinish.MATTE -> lerpColor(baseColor, Color.Black, 0.22f)
                PaintFinish.METALLIC -> lerpColor(baseColor, Color.Black, 0.34f)
                PaintFinish.CHROME -> lerpColor(baseColor, Color.Black, 0.42f)
            }

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(shadowColor, highlightColor, baseColor, shadowColor),
                    startY = -halfW,
                    endY = halfW
                ),
                topLeft = Offset(-halfL, -halfW),
                size = Size(len, wid),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius)
            )

            // Subtle Widebody Fender Flares
            if (spec.bodyStyle == CarBodyStyle.DRIFT_WIDEBODY || spec.bodyStyle == CarBodyStyle.HYPERCAR || tuning.stanceDrop > 0.7f) {
                val flareColor = lerpColor(baseColor, Color.Black, 0.16f)
                for (wx in listOf(frontWheelX, rearWheelX)) {
                    for (side in listOf(-1f, 1f)) {
                        drawRoundRect(
                            color = flareColor,
                            topLeft = Offset(wx - 12f, side * (halfW - 1.5f) - (if (side < 0) 2.5f else 0f)),
                            size = Size(24f, 4f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }
            }

            // Crisp metallic body outline
            drawRoundRect(
                color = lerpColor(baseColor, Color.Black, 0.55f),
                topLeft = Offset(-halfL, -halfW),
                size = Size(len, wid),
                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
                style = Stroke(width = 1.4f)
            )

            // 7. Front Bumper / Black Grille Detail (signature Tofaş front end!)
            if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) {
                // Iconic classic black SLX grille strip across nose
                drawRoundRect(
                    color = Color(0xFF12161E),
                    topLeft = Offset(halfL - 5.5f, -halfW + 4f),
                    size = Size(4.5f, wid - 8f),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
                // Chrome badge bar across center
                drawLine(
                    color = Color(0xFFDDE3EC),
                    start = Offset(halfL - 3.2f, -halfW * 0.45f),
                    end = Offset(halfL - 3.2f, halfW * 0.45f),
                    strokeWidth = 1.5f
                )
                // Black lower lip bumper
                drawRoundRect(
                    color = Color(0xFF1B2029),
                    topLeft = Offset(halfL - 2.5f, -halfW + 1f),
                    size = Size(3f, wid - 2f),
                    cornerRadius = CornerRadius(1.2f, 1.2f)
                )
                drawRoundRect(
                    color = Color(0xFF1B2029),
                    topLeft = Offset(-halfL - 0.5f, -halfW + 1f),
                    size = Size(3.5f, wid - 2f),
                    cornerRadius = CornerRadius(1.2f, 1.2f)
                )
            } else {
                // Modern sporty front splitter
                drawRoundRect(
                    color = Color(0xFF11161F),
                    topLeft = Offset(halfL - 4f, -halfW + 5f),
                    size = Size(4f, wid - 10f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }

            // 8. Hood (Carbon Option OR Twin Painted Creases)
            val hoodStart = halfL * 0.24f
            val hoodEnd = halfL - 5.5f
            if (tuning.carbonHood) {
                drawRoundRect(
                    color = Color(0xFF171A21),
                    topLeft = Offset(hoodStart, -halfW + 6f),
                    size = Size(hoodEnd - hoodStart, wid - 12f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                // Diagonal carbon weave highlights
                var cx = hoodStart + 3f
                while (cx < hoodEnd - 2f) {
                    drawLine(
                        color = Color(0xFF282E3A),
                        start = Offset(cx, -halfW + 7f),
                        end = Offset((cx + 5f).coerceAtMost(hoodEnd - 1f), halfW - 7f),
                        strokeWidth = 1.2f
                    )
                    cx += 6f
                }
            } else {
                // Sculpted hood crease lines
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(hoodStart, -halfW * 0.42f),
                    end = Offset(hoodEnd, -halfW * 0.34f),
                    strokeWidth = 1.3f
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(hoodStart, halfW * 0.42f),
                    end = Offset(hoodEnd, halfW * 0.34f),
                    strokeWidth = 1.3f
                )
            }

            // 9. Windshield, Roof, Rear Glass (tailored per body style)
            val frontGlassX = when (spec.bodyStyle) {
                CarBodyStyle.HYPERCAR -> halfL * 0.32f
                CarBodyStyle.WAGON -> halfL * 0.24f
                CarBodyStyle.TOFAS_BOXY -> halfL * 0.20f
                else -> halfL * 0.22f
            }
            val rearGlassX = when (spec.bodyStyle) {
                CarBodyStyle.WAGON -> -halfL + 6f
                CarBodyStyle.TOFAS_BOXY -> -halfL * 0.48f
                CarBodyStyle.HYPERCAR -> -halfL * 0.56f
                else -> -halfL * 0.52f
            }
            val cabinW = wid - (if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) 8.5f else 10f)
            val glassColor = Color(0xFF101824)
            val glassHighlight = Color(0xFF5D7A99).copy(alpha = 0.48f)

            // Front windshield
            drawRoundRect(
                color = glassColor,
                topLeft = Offset(frontGlassX - 12f, -cabinW / 2f),
                size = Size(16f, cabinW),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            // Specular diagonal glint on windshield
            drawLine(
                color = glassHighlight,
                start = Offset(frontGlassX - 9f, -cabinW * 0.34f),
                end = Offset(frontGlassX + 1f, cabinW * 0.14f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )

            // Rear glass
            drawRoundRect(
                color = glassColor,
                topLeft = Offset(rearGlassX - 2f, -cabinW / 2f + 1f),
                size = Size(13f, cabinW - 2f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Roof panel
            val roofLeft = rearGlassX + 9f
            val roofRight = frontGlassX - 10f
            val roofColor = if (spec.bodyStyle == CarBodyStyle.HYPERCAR) Color(0xFF141820) else lerpColor(baseColor, Color.White, 0.08f)
            drawRoundRect(
                color = roofColor,
                topLeft = Offset(roofLeft, -cabinW / 2f + 1.5f),
                size = Size((roofRight - roofLeft).coerceAtLeast(10f), cabinW - 3f),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            // Roof sunroof / moonroof accent on sporty trims
            if (spec.bodyStyle != CarBodyStyle.WAGON && (roofRight - roofLeft) > 16f) {
                drawRoundRect(
                    color = Color(0xFF0E151E),
                    topLeft = Offset(roofRight - 13f, -cabinW * 0.28f),
                    size = Size(9f, cabinW * 0.56f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }

            // Classic racing/roof shadow stripe for Tofaş Doğan SLX Mod
            if (spec.id == "tofas_dogan") {
                drawRect(
                    color = Color(0xFFFF6B1A).copy(alpha = 0.85f),
                    topLeft = Offset(hoodStart, -3.5f),
                    size = Size(hoodEnd - hoodStart, 2.5f)
                )
                drawRect(
                    color = Color(0xFFFF6B1A).copy(alpha = 0.85f),
                    topLeft = Offset(hoodStart, 1f),
                    size = Size(hoodEnd - hoodStart, 2.5f)
                )
            }

            // 10. Side Mirrors
            val mirrorX = frontGlassX - 5f
            for (side in listOf(-1f, 1f)) {
                drawRoundRect(
                    color = if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) Color(0xFF181D26) else baseColor,
                    topLeft = Offset(mirrorX, side * (halfW + 0.5f) - (if (side < 0) 4f else 0f)),
                    size = Size(6.5f, 4f),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }

            // 11. Rear Spoiler / GT Wing
            when (tuning.spoilerType) {
                SpoilerType.NONE -> Unit
                SpoilerType.LIP -> {
                    drawRoundRect(
                        color = lerpColor(baseColor, Color.Black, 0.35f),
                        topLeft = Offset(-halfL + 1f, -halfW + 3f),
                        size = Size(5f, wid - 6f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
                SpoilerType.SPORT -> {
                    drawRoundRect(
                        color = Color(0xFF151921),
                        topLeft = Offset(-halfL - 2f, -halfW + 1f),
                        size = Size(8f, wid - 2f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRect(
                        color = baseColor,
                        topLeft = Offset(-halfL - 0.5f, -halfW + 4f),
                        size = Size(4.5f, wid - 8f)
                    )
                }
                SpoilerType.GT_WING -> {
                    // Massive aggressive chassis-mounted wing!
                    drawRoundRect(
                        color = Color(0xFF0E1218),
                        topLeft = Offset(-halfL - 6f, -halfW - 3f),
                        size = Size(11f, wid + 6f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRect(
                        color = Color(0xFFFF6B1A),
                        topLeft = Offset(-halfL - 6f, -halfW - 3.5f),
                        size = Size(11f, 2.5f)
                    )
                    drawRect(
                        color = Color(0xFFFF6B1A),
                        topLeft = Offset(-halfL - 6f, halfW + 1f),
                        size = Size(11f, 2.5f)
                    )
                }
            }

            // 12. Headlights (crisp dual/rectangular lenses)
            val hlColor = if (headlightsOn) Color(0xFFFFFDE7) else Color(0xFFB0BEC5)
            val hlLen = if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) 3.5f else 4.5f
            val hlWid = if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) 11f else 9f
            for (side in listOf(-1f, 1f)) {
                val hy = if (side < 0) -halfW + 3f else halfW - 3f - hlWid
                drawRoundRect(
                    color = hlColor,
                    topLeft = Offset(halfL - hlLen + 0.5f, hy),
                    size = Size(hlLen, hlWid),
                    cornerRadius = CornerRadius(1.2f, 1.2f)
                )
                if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) {
                    val indY = if (side < 0) -halfW + 1.5f else halfW - 4.5f
                    drawRect(
                        color = Color(0xFFFF9800),
                        topLeft = Offset(halfL - 3.5f, indY),
                        size = Size(3f, 3f)
                    )
                }
            }

            // 13. Taillights, Brake Light Glow, Reverse White Lights
            val tailColor = if (braking) Color(0xFFFF1744) else Color(0xFFB71C1C)
            val tlWid = if (spec.bodyStyle == CarBodyStyle.TOFAS_BOXY) 12f else 10f
            for (side in listOf(-1f, 1f)) {
                val ty = if (side < 0) -halfW + 2.5f else halfW - 2.5f - tlWid
                if (braking) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFF1744).copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(-halfL - 1f, ty + tlWid * 0.5f),
                            radius = 22f
                        ),
                        radius = 22f,
                        center = Offset(-halfL - 1f, ty + tlWid * 0.5f)
                    )
                }
                drawRoundRect(
                    color = tailColor,
                    topLeft = Offset(-halfL - 0.5f, ty),
                    size = Size(4f, tlWid),
                    cornerRadius = CornerRadius(1.2f, 1.2f)
                )
                if (reversing) {
                    drawRect(
                        color = Color(0xFFFFFFFF),
                        topLeft = Offset(-halfL - 0.5f, ty + tlWid * 0.35f),
                        size = Size(3f, 3.5f)
                    )
                }
            }

            // 14. Blinkers / Turn Signals
            val amber = Color(0xFFFFAB00)
            if (leftBlinkerOn) {
                drawCircle(color = amber.copy(alpha = 0.45f), radius = 10f, center = Offset(halfL, -halfW + 4f))
                drawCircle(color = amber, radius = 3.2f, center = Offset(halfL - 1f, -halfW + 4f))
                drawCircle(color = amber.copy(alpha = 0.45f), radius = 10f, center = Offset(-halfL, -halfW + 4f))
                drawCircle(color = amber, radius = 3.2f, center = Offset(-halfL + 1f, -halfW + 4f))
            }
            if (rightBlinkerOn) {
                drawCircle(color = amber.copy(alpha = 0.45f), radius = 10f, center = Offset(halfL, halfW - 4f))
                drawCircle(color = amber, radius = 3.2f, center = Offset(halfL - 1f, halfW - 4f))
                drawCircle(color = amber.copy(alpha = 0.45f), radius = 10f, center = Offset(-halfL, halfW - 4f))
                drawCircle(color = amber, radius = 3.2f, center = Offset(-halfL + 1f, halfW - 4f))
            }
        }
    }

    private fun DrawScope.drawExhaustTips(
        halfL: Float,
        halfW: Float,
        tuning: CarTuning,
        exhaustHeat: Float
    ) {
        val tipMetal = Color(0xFF90A4AE)
        val titaniumBlue = Color(0xFF4FC3F7)
        val hotCore = lerpColor(Color(0xFF1A1D24), Color(0xFFFF5722), exhaustHeat)
        val isTi = tuning.exhaustType.id >= 2

        if (tuning.exhaustType.sideExit) {
            for (side in listOf(-1f, 1f)) {
                val px = -halfL * 0.35f
                val py = side * (halfW + 2.5f)
                drawRoundRect(
                    color = if (isTi) titaniumBlue else tipMetal,
                    topLeft = Offset(px - 3.5f, py - 2.5f),
                    size = Size(8f, 5f),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }
        } else {
            val offsets = when (tuning.exhaustType.tipCount) {
                1 -> listOf(halfW * 0.48f)
                2 -> listOf(-halfW * 0.46f, halfW * 0.46f)
                else -> listOf(-halfW * 0.58f, -halfW * 0.32f, halfW * 0.32f, halfW * 0.58f)
            }
            val tipLen = if (tuning.exhaustType.id == 4) 8.5f else 6.5f
            val tipWid = if (tuning.exhaustType.id == 4) 6f else 4.8f
            for (lat in offsets) {
                drawRoundRect(
                    color = if (isTi) titaniumBlue else tipMetal,
                    topLeft = Offset(-halfL - tipLen + 1f, lat - tipWid / 2f),
                    size = Size(tipLen, tipWid),
                    cornerRadius = CornerRadius(1.4f, 1.4f)
                )
                drawCircle(
                    color = hotCore,
                    radius = tipWid * 0.36f,
                    center = Offset(-halfL - tipLen + 2f, lat)
                )
            }
        }
    }

    private fun DrawScope.drawWheel(
        cx: Float,
        cy: Float,
        wLen: Float,
        wWid: Float,
        angleDeg: Float,
        caliperColor: Color
    ) {
        withTransform({
            translate(cx, cy)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            // Subtle caliper glint
            drawRoundRect(
                color = caliperColor.copy(alpha = 0.7f),
                topLeft = Offset(-wLen * 0.25f, -wWid * 0.58f),
                size = Size(wLen * 0.5f, wWid * 1.16f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            // Tire rubber
            drawRoundRect(
                color = Color(0xFF101317),
                topLeft = Offset(-wLen * 0.5f, -wWid * 0.5f),
                size = Size(wLen, wWid),
                cornerRadius = CornerRadius(2.4f, 2.4f)
            )
        }
    }

    fun DrawScope.drawSimpleCar(
        x: Float,
        y: Float,
        angleRad: Float,
        length: Float,
        width: Float,
        colorHex: Long,
        braking: Boolean = false,
        headlightsOn: Boolean = false
    ) {
        val halfL = length * 0.5f
        val halfW = width * 0.5f
        val body = Color(colorHex)
        val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()

        withTransform({
            translate(x, y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.38f),
                topLeft = Offset(-halfL + 4f, -halfW + 6f),
                size = Size(length, width),
                cornerRadius = CornerRadius(8f, 8f)
            )
            if (headlightsOn) {
                for (side in listOf(-1f, 1f)) {
                    val p = Path().apply {
                        moveTo(halfL, side * halfW * 0.5f)
                        lineTo(halfL + 135f, side * (halfW * 0.5f + 42f))
                        lineTo(halfL + 135f, side * (halfW * 0.5f - 22f))
                        close()
                    }
                    drawPath(
                        p,
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFFFF8E1).copy(alpha = 0.22f), Color.Transparent),
                            startX = halfL,
                            endX = halfL + 135f
                        )
                    )
                }
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(lerpColor(body, Color.Black, 0.25f), lerpColor(body, Color.White, 0.18f), lerpColor(body, Color.Black, 0.25f)),
                    startY = -halfW,
                    endY = halfW
                ),
                topLeft = Offset(-halfL, -halfW),
                size = Size(length, width),
                cornerRadius = CornerRadius(8f, 8f)
            )
            // Glass
            drawRoundRect(
                color = Color(0xFF131D2A),
                topLeft = Offset(halfL * 0.05f, -halfW + 5.5f),
                size = Size(13f, width - 11f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0xFF131D2A),
                topLeft = Offset(-halfL * 0.56f, -halfW + 6.5f),
                size = Size(10f, width - 13f),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
            // Headlights & Taillights
            drawRect(Color(0xFFFFF9C4), Offset(halfL - 3f, -halfW + 4f), Size(3f, 8f))
            drawRect(Color(0xFFFFF9C4), Offset(halfL - 3f, halfW - 12f), Size(3f, 8f))
            val tl = if (braking) Color(0xFFFF1744) else Color(0xFF9C1616)
            drawRect(tl, Offset(-halfL, -halfW + 4f), Size(3f, 9f))
            drawRect(tl, Offset(-halfL, halfW - 13f), Size(3f, 9f))
        }
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * f,
            green = a.green + (b.green - a.green) * f,
            blue = a.blue + (b.blue - a.blue) * f,
            alpha = a.alpha + (b.alpha - a.alpha) * f
        )
    }
}
