package com.pequenosherois.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pequenosherois.app.R
import com.pequenosherois.app.model.FaceTrackingData
import com.pequenosherois.app.model.HandTrackingData
import com.pequenosherois.app.model.HeroType
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import com.pequenosherois.app.model.VisionFrameState
import com.pequenosherois.app.model.WebShotState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MaskSpec(
    val bitmap: ImageBitmap,
    val eyeSpanFraction: Float,
    val eyeYFraction: Float
)

@Composable
fun HeroOverlayCanvas(
    frameState: VisionFrameState,
    selectedHero: HeroType,
    isHeroModeActive: Boolean,
    nowMs: Long,
    modifier: Modifier = Modifier
) {
    // Mascaras ilustradas (PNG com olhos e fundo transparentes)
    val supermanMask = ImageBitmap.imageResource(id = R.drawable.mask_superman)
    val batmanMask = ImageBitmap.imageResource(id = R.drawable.mask_batman)
    val spideyMask = ImageBitmap.imageResource(id = R.drawable.mask_spidey)
    val capMask = ImageBitmap.imageResource(id = R.drawable.mask_cap)
    val hulkMask = ImageBitmap.imageResource(id = R.drawable.mask_hulk)
    val spidermanMask = ImageBitmap.imageResource(id = R.drawable.mask_spiderman)

    // Luvas reais recortadas e Escudo do Cap
    val hulkGloveLeft = ImageBitmap.imageResource(id = R.drawable.glove_hulk_left)
    val hulkGloveRight = ImageBitmap.imageResource(id = R.drawable.glove_hulk_right)
    val spiderGloveLeft = ImageBitmap.imageResource(id = R.drawable.glove_spider_left)
    val spiderGloveRight = ImageBitmap.imageResource(id = R.drawable.glove_spider_right)
    val capShield = ImageBitmap.imageResource(id = R.drawable.shield_cap)

    val activeMaskSpec = when (selectedHero) {
        HeroType.SUPERMAN -> MaskSpec(supermanMask, eyeSpanFraction = 0.474f, eyeYFraction = 0.669f)
        HeroType.BATMAN -> MaskSpec(batmanMask, eyeSpanFraction = 0.448f, eyeYFraction = 0.588f)
        HeroType.SPIDEY -> MaskSpec(spideyMask, eyeSpanFraction = 0.383f, eyeYFraction = 0.675f)
        HeroType.CAP -> MaskSpec(capMask, eyeSpanFraction = 0.467f, eyeYFraction = 0.476f)
        HeroType.HULK -> MaskSpec(hulkMask, eyeSpanFraction = 0.375f, eyeYFraction = 0.503f)
        HeroType.SPIDERMAN -> MaskSpec(spidermanMask, eyeSpanFraction = 0.442f, eyeYFraction = 0.556f)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "heroEffects")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "animPhase"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!isHeroModeActive) return@Canvas

        val mapper = CoordinateMapper(
            imageWidth = frameState.imageWidth.toFloat(),
            imageHeight = frameState.imageHeight.toFloat(),
            canvasWidth = size.width,
            canvasHeight = size.height
        )

        val powers = frameState.activePowers
        val face = frameState.face
        val pose = frameState.pose
        val hands = frameState.hands

        // 1. CEU AZUL E NUVENS (Voo - somente bracos levantados)
        if (powers.isFlying) {
            drawBlueSkyFlightEffect(animPhase)
        }

        // 2. CAPA NOS OMBROS (Superman, Batman, ou quando estiver voando)
        if (selectedHero == HeroType.SUPERMAN || selectedHero == HeroType.BATMAN || powers.isFlying) {
            drawHeroCape(face, pose, mapper, selectedHero, animPhase)
        }

        // 3. MASCARA ILUSTRADA NOS OLHOS + EMBLEMAS (sem estrelinhas na aura!)
        if (face != null) {
            if (selectedHero == HeroType.HULK || powers.isFlexingGreen) {
                drawHulkFriendlyAura(face, mapper, pulse)
            }

            drawBitmapHeroMask(face, mapper, activeMaskSpec)

            when (selectedHero) {
                HeroType.SUPERMAN -> drawSupermanChestEmblem(face, pose, mapper)
                HeroType.BATMAN -> drawBatmanChestEmblem(face, pose, mapper)
                else -> Unit
            }
        }

        // 4. ACESSORIOS DE MAO POR HEROI (o poder "Ficar forte" NAO adiciona mao/luva!)
        when (selectedHero) {
            HeroType.SPIDERMAN, HeroType.SPIDEY -> {
                drawHeroGloveBitmaps(
                    hands = hands,
                    mapper = mapper,
                    leftBitmap = spiderGloveLeft,
                    rightBitmap = spiderGloveRight,
                    handScaleFactor = 1.32f
                )
            }
            HeroType.HULK -> {
                drawHeroGloveBitmaps(
                    hands = hands,
                    mapper = mapper,
                    leftBitmap = hulkGloveLeft,
                    rightBitmap = hulkGloveRight,
                    handScaleFactor = 1.35f
                )
            }
            HeroType.CAP -> {
                // Escudo do Cap na mao: 2x o tamanho real da mao identificada!
                drawCapShieldOnHands(
                    hands = hands,
                    mapper = mapper,
                    shieldBitmap = capShield
                )
            }
            HeroType.SUPERMAN, HeroType.BATMAN -> Unit
        }

        // 5. TEIA LANCADA NA DIRECAO DA CAMERA (apenas com gesto de "rock")
        powers.webShot?.let { shot ->
            drawScreenWebSplash(shot, mapper, nowMs)
        }
    }
}

private class CoordinateMapper(
    imageWidth: Float,
    imageHeight: Float,
    canvasWidth: Float,
    canvasHeight: Float
) {
    private val scale: Float
    private val offsetX: Float
    private val offsetY: Float
    private val scaledW: Float
    private val scaledH: Float

    init {
        val safeW = imageWidth.coerceAtLeast(1f)
        val safeH = imageHeight.coerceAtLeast(1f)
        scale = max(canvasWidth / safeW, canvasHeight / safeH)
        scaledW = safeW * scale
        scaledH = safeH * scale
        offsetX = (canvasWidth - scaledW) / 2f
        offsetY = (canvasHeight - scaledH) / 2f
    }

    fun map(point: Point2D): Offset {
        return Offset(
            x = offsetX + point.x * scaledW,
            y = offsetY + point.y * scaledH
        )
    }

    fun scaleHandSize(normSize: Float): Float = normSize * max(scaledW, scaledH)
}

private fun DrawScope.drawBitmapHeroMask(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    spec: MaskSpec
) {
    val leftEye = mapper.map(face.leftEyeCenter)
    val rightEye = mapper.map(face.rightEyeCenter)

    val eyeDist = hypot((rightEye.x - leftEye.x).toDouble(), (rightEye.y - leftEye.y).toDouble()).toFloat()
        .coerceAtLeast(36f)
    val center = Offset((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)
    val angleDeg = Math.toDegrees(
        atan2((rightEye.y - leftEye.y).toDouble(), (rightEye.x - leftEye.x).toDouble())
    ).toFloat()

    val maskWidth = (eyeDist / spec.eyeSpanFraction) * 1.04f
    val aspect = spec.bitmap.height.toFloat() / spec.bitmap.width.toFloat().coerceAtLeast(1f)
    val maskHeight = maskWidth * aspect

    val dstLeft = (center.x - maskWidth / 2f).roundToInt()
    val dstTop = (center.y - maskHeight * spec.eyeYFraction).roundToInt()

    rotate(degrees = angleDeg, pivot = center) {
        drawImage(
            image = spec.bitmap,
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(maskWidth.roundToInt().coerceAtLeast(1), maskHeight.roundToInt().coerceAtLeast(1))
        )
    }
}

/**
 * Desenha as luvas no tamanho real (1:1) da mao identificada pelo app (do pulso ate a ponta dos dedos).
 */
private fun DrawScope.drawHeroGloveBitmaps(
    hands: List<HandTrackingData>,
    mapper: CoordinateMapper,
    leftBitmap: ImageBitmap,
    rightBitmap: ImageBitmap,
    handScaleFactor: Float
) {
    hands.forEach { hand ->
        val palm = mapper.map(hand.palmCenter)
        val wrist = mapper.map(hand.wrist)
        val isLeftSide = hand.palmCenter.x < 0.5f
        val bmp = if (isLeftSide) leftBitmap else rightBitmap

        val rawAngle = Math.toDegrees(
            atan2((palm.y - wrist.y).toDouble(), (palm.x - wrist.x).toDouble())
        ).toFloat() + 90f

        val realHandPx = mapper.scaleHandSize(hand.fullHandSize).coerceIn(110f, size.height * 0.72f)
        val dstH = (realHandPx * handScaleFactor).roundToInt().coerceAtLeast(1)
        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val dstW = (dstH * aspect).roundToInt().coerceAtLeast(1)

        val dstLeft = (palm.x - dstW / 2f).roundToInt()
        val dstTop = (palm.y - dstH * 0.45f).roundToInt()

        rotate(degrees = rawAngle, pivot = palm) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(dstLeft, dstTop),
                dstSize = IntSize(dstW, dstH)
            )
        }
    }
}

/**
 * Desenha o escudo do Cap na mao identificada, com diametro = 2x o tamanho real da mao!
 */
private fun DrawScope.drawCapShieldOnHands(
    hands: List<HandTrackingData>,
    mapper: CoordinateMapper,
    shieldBitmap: ImageBitmap
) {
    hands.forEach { hand ->
        val palm = mapper.map(hand.palmCenter)
        val realHandPx = mapper.scaleHandSize(hand.fullHandSize).coerceIn(110f, size.height * 0.45f)
        val shieldDiameter = (realHandPx * 2.0f).roundToInt().coerceAtLeast(1)

        val dstLeft = (palm.x - shieldDiameter / 2f).roundToInt()
        val dstTop = (palm.y - shieldDiameter / 2f).roundToInt()

        drawImage(
            image = shieldBitmap,
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(shieldDiameter, shieldDiameter)
        )
    }
}

private fun DrawScope.drawScreenWebSplash(
    shot: WebShotState,
    mapper: CoordinateMapper,
    nowMs: Long
) {
    val elapsed = (nowMs - shot.triggeredAtMs).coerceAtLeast(0L)
    val duration = 1_500f
    val t = (elapsed / duration).coerceIn(0f, 1f)

    val expandProgress = (elapsed / 260f).coerceIn(0f, 1f)
    val fadeAlpha = if (t < 0.72f) 1f else ((1f - t) / 0.28f).coerceIn(0f, 1f)

    val origin = mapper.map(shot.origin)
    val impact = mapper.map(shot.target)

    val currentTip = Offset(
        x = origin.x + (impact.x - origin.x) * expandProgress,
        y = origin.y + (impact.y - origin.y) * expandProgress
    )

    drawLine(
        color = Color(0x88000000).copy(alpha = 0.55f * fadeAlpha),
        start = origin,
        end = currentTip,
        strokeWidth = 22f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = 0.96f * fadeAlpha),
        start = origin,
        end = currentTip,
        strokeWidth = 14f,
        cap = StrokeCap.Round
    )

    val webRadius = size.width * 0.44f * expandProgress
    if (webRadius > 20f) {
        val spokes = 10
        val rings = listOf(0.24f, 0.48f, 0.74f, 1.0f)

        for (i in 0 until spokes) {
            val angle = (i * 2.0 * Math.PI / spokes) + 0.18
            val endPt = Offset(
                impact.x + (cos(angle) * webRadius).toFloat(),
                impact.y + (sin(angle) * webRadius).toFloat()
            )
            drawLine(
                color = Color(0x77000000).copy(alpha = 0.45f * fadeAlpha),
                start = impact,
                end = endPt,
                strokeWidth = 13f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.95f * fadeAlpha),
                start = impact,
                end = endPt,
                strokeWidth = 8f,
                cap = StrokeCap.Round
            )
        }

        rings.forEach { ringFrac ->
            val r = webRadius * ringFrac
            val webRing = Path()
            for (i in 0 until spokes) {
                val a1 = (i * 2.0 * Math.PI / spokes) + 0.18
                val a2 = ((i + 1) * 2.0 * Math.PI / spokes) + 0.18
                val aMid = (a1 + a2) / 2.0

                val p1 = Offset(impact.x + (cos(a1) * r).toFloat(), impact.y + (sin(a1) * r).toFloat())
                val p2 = Offset(impact.x + (cos(a2) * r).toFloat(), impact.y + (sin(a2) * r).toFloat())
                val ctrl = Offset(
                    impact.x + (cos(aMid) * r * 0.84f).toFloat(),
                    impact.y + (sin(aMid) * r * 0.84f).toFloat()
                )
                if (i == 0) webRing.moveTo(p1.x, p1.y)
                webRing.quadraticTo(ctrl.x, ctrl.y, p2.x, p2.y)
            }
            webRing.close()

            drawPath(
                path = webRing,
                color = Color(0x66000000).copy(alpha = 0.4f * fadeAlpha),
                style = Stroke(width = 10f, join = StrokeJoin.Round)
            )
            drawPath(
                path = webRing,
                color = Color.White.copy(alpha = 0.92f * fadeAlpha),
                style = Stroke(width = 6f, join = StrokeJoin.Round)
            )
        }

        drawCircle(
            color = Color.White.copy(alpha = 0.92f * fadeAlpha),
            radius = 22f * expandProgress,
            center = impact
        )
    }
}

private fun DrawScope.drawBlueSkyFlightEffect(animPhase: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xCC0288D1),
                Color(0x8829B6F6),
                Color(0x2281D4FA),
                Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.78f
        ),
        size = size
    )

    val cloudOffset = animPhase * size.height * 0.45f
    drawCloud(Offset(size.width * 0.18f, (size.height * 0.12f + cloudOffset) % (size.height * 0.55f)), 65f)
    drawCloud(Offset(size.width * 0.80f, (size.height * 0.28f + cloudOffset * 1.2f) % (size.height * 0.6f)), 78f)
    drawCloud(Offset(size.width * 0.50f, (size.height * 0.05f + cloudOffset * 0.8f) % (size.height * 0.45f)), 55f)

    for (i in 0 until 8) {
        val xPos = if (i % 2 == 0) size.width * (0.04f + i * 0.02f) else size.width * (0.96f - i * 0.02f)
        val yStart = ((animPhase * 1.8f + i * 0.17f) % 1f) * size.height
        drawLine(
            color = Color(0xAAFFFFFF),
            start = Offset(xPos, yStart),
            end = Offset(xPos, yStart + 90f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCloud(center: Offset, radius: Float) {
    val cloudColor = Color(0xDDFFFFFF)
    drawCircle(cloudColor, radius * 0.65f, center)
    drawCircle(cloudColor, radius * 0.52f, center + Offset(-radius * 0.55f, radius * 0.12f))
    drawCircle(cloudColor, radius * 0.55f, center + Offset(radius * 0.55f, radius * 0.10f))
    drawCircle(cloudColor, radius * 0.45f, center + Offset(0f, -radius * 0.30f))
}

private fun DrawScope.drawHeroCape(
    face: FaceTrackingData?,
    pose: PoseTrackingData?,
    mapper: CoordinateMapper,
    hero: HeroType,
    animPhase: Float
) {
    val leftShoulder: Offset
    val rightShoulder: Offset

    if (pose?.leftShoulder != null && pose.rightShoulder != null) {
        leftShoulder = mapper.map(pose.leftShoulder)
        rightShoulder = mapper.map(pose.rightShoulder)
    } else if (face != null) {
        val chin = mapper.map(face.chin)
        val leftCheek = mapper.map(face.leftCheek)
        val rightCheek = mapper.map(face.rightCheek)
        val faceW = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()
        leftShoulder = Offset(chin.x - faceW * 0.95f, chin.y + faceW * 0.35f)
        rightShoulder = Offset(chin.x + faceW * 0.95f, chin.y + faceW * 0.35f)
    } else {
        return
    }

    val flutter = sin(animPhase * 2f * Math.PI).toFloat() * 22f
    val capeColor = when (hero) {
        HeroType.BATMAN -> Color(0xDD1A1A1A)
        HeroType.HULK -> Color(0xAA6A1B9A)
        HeroType.CAP -> Color(0xBB1E4E9A)
        HeroType.SPIDERMAN, HeroType.SPIDEY -> Color(0xBBD50000)
        HeroType.SUPERMAN -> Color(0xDDD32F2F)
    }

    val capePath = Path().apply {
        moveTo(leftShoulder.x, leftShoulder.y)
        lineTo(rightShoulder.x, rightShoulder.y)
        lineTo(rightShoulder.x + 85f + flutter, size.height)
        lineTo(leftShoulder.x - 85f + flutter, size.height)
        close()
    }
    drawPath(capePath, color = capeColor)

    drawLine(
        color = Color(0xFFFFD600),
        start = leftShoulder,
        end = rightShoulder,
        strokeWidth = 10f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSupermanChestEmblem(
    face: FaceTrackingData,
    pose: PoseTrackingData?,
    mapper: CoordinateMapper
) {
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val chin = mapper.map(face.chin)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()

    val chestCenter = if (pose?.leftShoulder != null && pose.rightShoulder != null) {
        val ls = mapper.map(pose.leftShoulder)
        val rs = mapper.map(pose.rightShoulder)
        Offset((ls.x + rs.x) / 2f, (ls.y + rs.y) / 2f + faceWidth * 0.65f)
    } else {
        Offset(chin.x, chin.y + faceWidth * 0.95f)
    }

    val shieldW = faceWidth * 0.64f
    val shieldH = faceWidth * 0.52f
    val diamond = Path().apply {
        moveTo(chestCenter.x - shieldW * 0.35f, chestCenter.y - shieldH * 0.5f)
        lineTo(chestCenter.x + shieldW * 0.35f, chestCenter.y - shieldH * 0.5f)
        lineTo(chestCenter.x + shieldW * 0.5f, chestCenter.y - shieldH * 0.1f)
        lineTo(chestCenter.x, chestCenter.y + shieldH * 0.55f)
        lineTo(chestCenter.x - shieldW * 0.5f, chestCenter.y - shieldH * 0.1f)
        close()
    }
    drawPath(diamond, color = Color(0xFFFFD600))
    drawPath(diamond, color = Color(0xFFD32F2F), style = Stroke(width = 9f))

    val sPath = Path().apply {
        moveTo(chestCenter.x + shieldW * 0.20f, chestCenter.y - shieldH * 0.25f)
        cubicTo(
            chestCenter.x - shieldW * 0.30f, chestCenter.y - shieldH * 0.30f,
            chestCenter.x + shieldW * 0.30f, chestCenter.y + shieldH * 0.15f,
            chestCenter.x - shieldW * 0.18f, chestCenter.y + shieldH * 0.22f
        )
    }
    drawPath(sPath, color = Color(0xFFD32F2F), style = Stroke(width = 11f, cap = StrokeCap.Round))
}

private fun DrawScope.drawBatmanChestEmblem(
    face: FaceTrackingData,
    pose: PoseTrackingData?,
    mapper: CoordinateMapper
) {
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val chin = mapper.map(face.chin)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()

    val chestCenter = if (pose?.leftShoulder != null && pose.rightShoulder != null) {
        val ls = mapper.map(pose.leftShoulder)
        val rs = mapper.map(pose.rightShoulder)
        Offset((ls.x + rs.x) / 2f, (ls.y + rs.y) / 2f + faceWidth * 0.65f)
    } else {
        Offset(chin.x, chin.y + faceWidth * 0.95f)
    }

    val ovalW = faceWidth * 0.68f
    val ovalH = faceWidth * 0.38f
    drawOval(
        color = Color(0xFFFFD600),
        topLeft = Offset(chestCenter.x - ovalW / 2f, chestCenter.y - ovalH / 2f),
        size = Size(ovalW, ovalH)
    )
    drawOval(
        color = Color(0xFF1A1A1A),
        topLeft = Offset(chestCenter.x - ovalW / 2f, chestCenter.y - ovalH / 2f),
        size = Size(ovalW, ovalH),
        style = Stroke(width = 7f)
    )

    val bat = Path().apply {
        moveTo(chestCenter.x - ovalW * 0.38f, chestCenter.y)
        lineTo(chestCenter.x - ovalW * 0.18f, chestCenter.y - ovalH * 0.26f)
        lineTo(chestCenter.x - ovalW * 0.07f, chestCenter.y - ovalH * 0.10f)
        lineTo(chestCenter.x, chestCenter.y - ovalH * 0.28f)
        lineTo(chestCenter.x + ovalW * 0.07f, chestCenter.y - ovalH * 0.10f)
        lineTo(chestCenter.x + ovalW * 0.18f, chestCenter.y - ovalH * 0.26f)
        lineTo(chestCenter.x + ovalW * 0.38f, chestCenter.y)
        lineTo(chestCenter.x + ovalW * 0.16f, chestCenter.y + ovalH * 0.12f)
        lineTo(chestCenter.x, chestCenter.y + ovalH * 0.28f)
        lineTo(chestCenter.x - ovalW * 0.16f, chestCenter.y + ovalH * 0.12f)
        close()
    }
    drawPath(bat, color = Color(0xFF1A1A1A))
}

private fun DrawScope.drawHulkFriendlyAura(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    pulse: Float
) {
    val forehead = mapper.map(face.forehead)
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val chin = mapper.map(face.chin)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()
    val center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x2276FF03), Color(0x7700E676), Color.Transparent),
            center = center,
            radius = faceWidth * 1.15f * pulse
        ),
        radius = faceWidth * 1.15f * pulse,
        center = center
    )
}
