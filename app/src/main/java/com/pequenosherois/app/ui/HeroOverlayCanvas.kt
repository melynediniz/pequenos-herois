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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pequenosherois.app.model.FaceTrackingData
import com.pequenosherois.app.model.HeroType
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import com.pequenosherois.app.model.VisionFrameState
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

@Composable
fun HeroOverlayCanvas(
    frameState: VisionFrameState,
    selectedHero: HeroType,
    isHeroModeActive: Boolean,
    modifier: Modifier = Modifier
) {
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
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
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

        // 1. CEU AZUL E NUVENS (quando o poder de Voo estiver ativo)
        if (powers.isFlying) {
            drawBlueSkyFlightEffect(animPhase)
        }

        // 2. CAPA NOS OMBROS (Superman, ou capa heroica atras do tronco)
        if (selectedHero == HeroType.SUPERMAN || powers.isFlying) {
            drawHeroCape(face, pose, mapper, selectedHero, animPhase)
        }

        // 3. ROSTO / MASCARA / TRANSFORMACAO DO HEROI
        if (face != null) {
            // Se fizer muque com poder verde ativo, sobrepoe transformacao verde mesmo em outros herois!
            val showGreenTransform = selectedHero == HeroType.HULK || powers.isFlexingGreen

            if (showGreenTransform) {
                drawHulkGreenOverlay(face, mapper, pulse, isSuperFlex = powers.isFlexingGreen)
            }

            when (selectedHero) {
                HeroType.SUPERMAN -> drawSupermanFaceAndChest(face, pose, mapper, pulse)
                HeroType.SPIDERMAN -> drawSpiderMask(face, mapper, isSpideyKid = false)
                HeroType.SPIDEY -> drawSpiderMask(face, mapper, isSpideyKid = true)
                HeroType.HULK -> {
                    // Ja desenhado acima com aura e cabelo estilizado
                }
            }

            // Brilhos alegres ao redor da cabeca enquanto mastiga
            if (frameState.isChewingNow) {
                drawChewingSparkles(face, mapper, animPhase, selectedHero.accentColor)
            }
        }

        // 4. ACESSORIOS DE MAO / TEIA SAINDO DAS MAOS
        if (powers.isShootingWeb) {
            drawWebShooters(
                leftOrigin = powers.webOriginLeft?.let { mapper.map(it) },
                rightOrigin = powers.webOriginRight?.let { mapper.map(it) },
                animPhase = animPhase
            )
        }

        // 5. AURA DE SUPER FORCA NO MUQUE
        if (powers.isFlexingGreen && pose != null) {
            drawMusclePowerWaves(pose, mapper, pulse)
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
}

private fun DrawScope.drawBlueSkyFlightEffect(animPhase: Float) {
    // Gradiente de ceu azul luminoso vindo do topo e laterais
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

    // Nuvens fofas passando para dar sensacao de voo
    val cloudOffset = animPhase * size.height * 0.45f
    drawCloud(Offset(size.width * 0.18f, (size.height * 0.12f + cloudOffset) % (size.height * 0.55f)), 65f)
    drawCloud(Offset(size.width * 0.80f, (size.height * 0.28f + cloudOffset * 1.2f) % (size.height * 0.6f)), 78f)
    drawCloud(Offset(size.width * 0.50f, (size.height * 0.05f + cloudOffset * 0.8f) % (size.height * 0.45f)), 55f)

    // Linhas de velocidade do vento nas bordas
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
        HeroType.HULK -> Color(0xAA6A1B9A)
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

    // Gola dourada da capa
    drawLine(
        color = Color(0xFFFFD600),
        start = leftShoulder,
        end = rightShoulder,
        strokeWidth = 10f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSupermanFaceAndChest(
    face: FaceTrackingData,
    pose: PoseTrackingData?,
    mapper: CoordinateMapper,
    pulse: Float
) {
    val forehead = mapper.map(face.forehead)
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val chin = mapper.map(face.chin)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()

    // Aura dourada/azul suave em volta da cabeca
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x001565C0), Color(0x44FFD600), Color.Transparent),
            center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f),
            radius = faceWidth * 0.95f * pulse
        ),
        radius = faceWidth * 0.95f * pulse,
        center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f)
    )

    // Cachinho classico do Superman na testa
    val curlPath = Path().apply {
        moveTo(forehead.x + faceWidth * 0.08f, forehead.y - faceWidth * 0.05f)
        cubicTo(
            forehead.x - faceWidth * 0.14f, forehead.y + faceWidth * 0.06f,
            forehead.x + faceWidth * 0.12f, forehead.y + faceWidth * 0.22f,
            forehead.x - faceWidth * 0.06f, forehead.y + faceWidth * 0.19f
        )
    }
    drawPath(curlPath, color = Color(0xFF1A1A1A), style = Stroke(width = faceWidth * 0.055f, cap = StrokeCap.Round))

    // Emblema de diamante no peito
    val chestCenter = if (pose?.leftShoulder != null && pose.rightShoulder != null) {
        val ls = mapper.map(pose.leftShoulder)
        val rs = mapper.map(pose.rightShoulder)
        Offset((ls.x + rs.x) / 2f, (ls.y + rs.y) / 2f + faceWidth * 0.65f)
    } else {
        Offset(chin.x, chin.y + faceWidth * 0.95f)
    }

    val shieldW = faceWidth * 0.62f
    val shieldH = faceWidth * 0.50f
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

    // Traco em "S" estilizado dentro do emblema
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

private fun DrawScope.drawSpiderMask(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    isSpideyKid: Boolean
) {
    if (face.faceOutline.size < 10) return

    val mappedOutline = face.faceOutline.map { mapper.map(it) }
    val maskPath = Path().apply {
        moveTo(mappedOutline.first().x, mappedOutline.first().y)
        for (i in 1 until mappedOutline.size) {
            lineTo(mappedOutline[i].x, mappedOutline[i].y)
        }
        close()
    }

    val maskRed = if (isSpideyKid) Color(0xD8FF1744) else Color(0xD8D50000)
    drawPath(maskPath, color = maskRed)

    // Linhas de teia saindo do centro entre os olhos
    val nose = mapper.map(face.noseTip)
    val leftEye = mapper.map(face.leftEyeCenter)
    val rightEye = mapper.map(face.rightEyeCenter)
    val bridge = Offset((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)

    for (i in mappedOutline.indices step 3) {
        drawLine(
            color = Color(0xAA111111),
            start = bridge,
            end = mappedOutline[i],
            strokeWidth = if (isSpideyKid) 2.5f else 3.2f
        )
    }

    // Aneis concentricos da teia
    val faceWidth = hypot(
        (mapper.map(face.rightCheek).x - mapper.map(face.leftCheek).x).toDouble(),
        (mapper.map(face.rightCheek).y - mapper.map(face.leftCheek).y).toDouble()
    ).toFloat()

    for (ring in listOf(0.22f, 0.38f, 0.54f)) {
        drawCircle(
            color = Color(0x88111111),
            radius = faceWidth * ring,
            center = bridge,
            style = Stroke(width = 2.5f)
        )
    }

    // Olhos brancos grandes de super-heroi
    val eyeW = faceWidth * (if (isSpideyKid) 0.30f else 0.27f)
    val eyeH = faceWidth * (if (isSpideyKid) 0.22f else 0.17f)
    val borderStroke = if (isSpideyKid) 10f else 8f

    drawOval(
        color = Color.White,
        topLeft = Offset(leftEye.x - eyeW / 2f, leftEye.y - eyeH / 2f),
        size = Size(eyeW, eyeH)
    )
    drawOval(
        color = Color(0xFF111111),
        topLeft = Offset(leftEye.x - eyeW / 2f, leftEye.y - eyeH / 2f),
        size = Size(eyeW, eyeH),
        style = Stroke(width = borderStroke)
    )

    drawOval(
        color = Color.White,
        topLeft = Offset(rightEye.x - eyeW / 2f, rightEye.y - eyeH / 2f),
        size = Size(eyeW, eyeH)
    )
    drawOval(
        color = Color(0xFF111111),
        topLeft = Offset(rightEye.x - eyeW / 2f, rightEye.y - eyeH / 2f),
        size = Size(eyeW, eyeH),
        style = Stroke(width = borderStroke)
    )

    // Abertura discreta na boca para os pais verem a crianca mastigando!
    val mouth = mapper.map(face.mouthCenter)
    drawOval(
        color = Color(0x33FFFFFF),
        topLeft = Offset(mouth.x - faceWidth * 0.14f, mouth.y - faceWidth * 0.08f),
        size = Size(faceWidth * 0.28f, faceWidth * 0.16f)
    )

    // Brilho fofo no nariz no modo Spidey
    if (isSpideyKid) {
        drawCircle(Color(0x55FFFFFF), radius = faceWidth * 0.04f, center = nose)
    }
}

private fun DrawScope.drawHulkGreenOverlay(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    pulse: Float,
    isSuperFlex: Boolean
) {
    if (face.faceOutline.size < 10) return

    val mappedOutline = face.faceOutline.map { mapper.map(it) }
    val facePath = Path().apply {
        moveTo(mappedOutline.first().x, mappedOutline.first().y)
        for (i in 1 until mappedOutline.size) {
            lineTo(mappedOutline[i].x, mappedOutline[i].y)
        }
        close()
    }

    // Pele verde semitransparente mantendo a expressao real da crianca visivel
    val greenAlpha = if (isSuperFlex) 0.58f else 0.45f
    drawPath(facePath, color = Color(0xFF2E7D32).copy(alpha = greenAlpha))

    val forehead = mapper.map(face.forehead)
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val chin = mapper.map(face.chin)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()

    // Aura verde de energia ao redor
    val center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x6676FF03), Color.Transparent),
            center = center,
            radius = faceWidth * 1.05f * pulse
        ),
        radius = faceWidth * 1.05f * pulse,
        center = center
    )

    // Cabelo estilizado do Hulk na testa
    val hairPath = Path().apply {
        moveTo(leftCheek.x, forehead.y + faceWidth * 0.05f)
        lineTo(forehead.x - faceWidth * 0.25f, forehead.y - faceWidth * 0.22f)
        lineTo(forehead.x, forehead.y - faceWidth * 0.14f)
        lineTo(forehead.x + faceWidth * 0.25f, forehead.y - faceWidth * 0.22f)
        lineTo(rightCheek.x, forehead.y + faceWidth * 0.05f)
        lineTo(forehead.x + faceWidth * 0.15f, forehead.y - faceWidth * 0.02f)
        lineTo(forehead.x, forehead.y + faceWidth * 0.06f)
        lineTo(forehead.x - faceWidth * 0.15f, forehead.y - faceWidth * 0.02f)
        close()
    }
    drawPath(hairPath, color = Color(0xDD1B1B1B))
}

private fun DrawScope.drawWebShooters(
    leftOrigin: Offset?,
    rightOrigin: Offset?,
    animPhase: Float
) {
    listOfNotNull(leftOrigin, rightOrigin).forEach { origin ->
        // Bracelete lancador de teia no pulso
        drawCircle(color = Color(0xFFE53935), radius = 24f, center = origin)
        drawCircle(color = Color.White, radius = 12f, center = origin)

        // Jato principal de teia indo para o topo da tela
        val targetTop = Offset(
            x = origin.x + (size.width / 2f - origin.x) * 0.35f,
            y = 0f
        )
        val progress = (animPhase * 2f) % 1f
        val currentEnd = Offset(
            x = origin.x + (targetTop.x - origin.x) * (0.4f + 0.6f * progress),
            y = origin.y + (targetTop.y - origin.y) * (0.4f + 0.6f * progress)
        )

        drawLine(
            color = Color(0xF0FFFFFF),
            start = origin,
            end = currentEnd,
            strokeWidth = 9f,
            cap = StrokeCap.Round
        )

        // Fios laterais de teia
        for (spread in listOf(-70f, 70f)) {
            drawLine(
                color = Color(0xBBFFFFFF),
                start = origin,
                end = Offset(currentEnd.x + spread, currentEnd.y + 40f),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
        }

        // Teia em leque na ponta
        drawCircle(
            color = Color(0xCCFFFFFF),
            radius = 34f,
            center = currentEnd,
            style = Stroke(width = 4f)
        )
        drawCircle(
            color = Color(0x99FFFFFF),
            radius = 56f,
            center = currentEnd,
            style = Stroke(width = 3f)
        )
    }
}

private fun DrawScope.drawMusclePowerWaves(
    pose: PoseTrackingData,
    mapper: CoordinateMapper,
    pulse: Float
) {
    // Ondas verdes de impacto saindo dos cotovelos/biceps quando faz muque
    listOfNotNull(pose.leftElbow, pose.rightElbow).forEach { elbowPt ->
        val center = mapper.map(elbowPt)
        drawCircle(
            color = Color(0x8876FF03),
            radius = 55f * pulse,
            center = center,
            style = Stroke(width = 8f)
        )
        drawCircle(
            color = Color(0x5500E676),
            radius = 85f * pulse,
            center = center,
            style = Stroke(width = 5f)
        )
    }
}

private fun DrawScope.drawChewingSparkles(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    animPhase: Float,
    color: Color
) {
    val forehead = mapper.map(face.forehead)
    val leftCheek = mapper.map(face.leftCheek)
    val rightCheek = mapper.map(face.rightCheek)
    val faceWidth = hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat()

    for (i in 0 until 6) {
        val angle = (animPhase * 2f * Math.PI) + (i * Math.PI / 3.0)
        val radius = faceWidth * 0.85f
        val x = forehead.x + (cos(angle) * radius).toFloat()
        val y = forehead.y + (sin(angle) * radius * 0.55f).toFloat()
        drawCircle(color = color, radius = 10f, center = Offset(x, y))
        drawCircle(color = Color.White, radius = 5f, center = Offset(x, y))
    }
}
