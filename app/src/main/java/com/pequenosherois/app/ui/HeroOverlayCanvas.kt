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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.math.sin

@Composable
fun HeroOverlayCanvas(
    frameState: VisionFrameState,
    selectedHero: HeroType,
    isHeroModeActive: Boolean,
    nowMs: Long,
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
        initialValue = 0.88f,
        targetValue = 1.14f,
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

        // 1. CEU AZUL E NUVENS (Voo)
        if (powers.isFlying) {
            drawBlueSkyFlightEffect(animPhase)
        }

        // 2. CAPA NOS OMBROS (Superman, Batman, ou quando estiver voando)
        if (selectedHero == HeroType.SUPERMAN || selectedHero == HeroType.BATMAN || powers.isFlying) {
            drawHeroCape(face, pose, mapper, selectedHero, animPhase)
        }

        // 3. PODER: FICAR GRANDE E MUSCULOSO (bracos/ombros gigantes de heroi)
        if (powers.isBigStrong && pose != null) {
            drawBigMuscularPower(
                pose = pose,
                mapper = mapper,
                hero = selectedHero,
                isGreen = powers.isFlexingGreen || selectedHero == HeroType.HULK,
                pulse = pulse
            )
        }

        // 4. ADERECOS AMIGAVEIS NO ROSTO E PEITO (mantendo o rosto da crianca 100% reconhecivel!)
        if (face != null) {
            when (selectedHero) {
                HeroType.SUPERMAN -> drawSupermanAccessories(face, pose, mapper, pulse)
                HeroType.SPIDERMAN -> drawHeroGoggles(
                    face = face,
                    mapper = mapper,
                    frameColor = Color(0xFFD50000),
                    trimColor = Color(0xFF1565C0),
                    lensTint = Color(0x3329B6F6),
                    addBatEars = false,
                    addWebLines = true
                )
                HeroType.SPIDEY -> drawHeroGoggles(
                    face = face,
                    mapper = mapper,
                    frameColor = Color(0xFFFF1744),
                    trimColor = Color(0xFF00B0FF),
                    lensTint = Color(0x2800E5FF),
                    addBatEars = false,
                    addWebLines = true
                )
                HeroType.BATMAN -> {
                    drawHeroGoggles(
                        face = face,
                        mapper = mapper,
                        frameColor = Color(0xFF1A1A1A),
                        trimColor = Color(0xFFFFD600),
                        lensTint = Color(0x22000000),
                        addBatEars = true,
                        addWebLines = false
                    )
                    drawBatmanChestEmblem(face, pose, mapper)
                }
                HeroType.HULK -> drawHulkFriendlyAura(face, mapper, pulse)
            }

            // Aura verde amigavel quando o poder "Ficar verde no muque" dispara
            if (powers.isFlexingGreen && selectedHero != HeroType.HULK) {
                drawHulkFriendlyAura(face, mapper, pulse)
            }

            // Estrelinhas alegres ao redor da cabeca enquanto mastiga
            if (frameState.isChewingNow) {
                drawChewingSparkles(face, mapper, animPhase, selectedHero.accentColor)
            }
        }

        // 5. LUVAS DE HEROI NAS MAOS (Homem-Aranha, Spidey, Hulk)
        if (hands.isNotEmpty()) {
            drawHeroGloves(
                hands = hands,
                mapper = mapper,
                hero = selectedHero,
                isGreenPower = powers.isFlexingGreen,
                isBigStrong = powers.isBigStrong
            )
        }

        // 6. TEIA LANCADA NA DIRECAO DA CAMERA (apenas com gesto de "rock")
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

    fun scaleDistance(normDist: Float): Float = normDist * scaledW
}

/**
 * Desenha oculos/antifaz de super-heroi (estilo oculos divertido),
 * deixando olhos, nariz, bochechas e boca da crianca totalmente visiveis.
 */
private fun DrawScope.drawHeroGoggles(
    face: FaceTrackingData,
    mapper: CoordinateMapper,
    frameColor: Color,
    trimColor: Color,
    lensTint: Color,
    addBatEars: Boolean,
    addWebLines: Boolean
) {
    val leftEye = mapper.map(face.leftEyeCenter)
    val rightEye = mapper.map(face.rightEyeCenter)
    val forehead = mapper.map(face.forehead)

    val eyeDist = hypot((rightEye.x - leftEye.x).toDouble(), (rightEye.y - leftEye.y).toDouble()).toFloat()
        .coerceAtLeast(40f)
    val center = Offset((leftEye.x + rightEye.x) / 2f, (leftEye.y + rightEye.y) / 2f)
    val angleDeg = Math.toDegrees(atan2((rightEye.y - leftEye.y).toDouble(), (rightEye.x - leftEye.x).toDouble())).toFloat()

    rotate(degrees = angleDeg, pivot = center) {
        val goggleW = eyeDist * 2.25f
        val goggleH = eyeDist * 0.88f
        val topLeft = Offset(center.x - goggleW / 2f, center.y - goggleH / 2f)

        // Faixa/armacao externa dos oculos de heroi
        drawRoundRect(
            color = frameColor.copy(alpha = 0.90f),
            topLeft = topLeft,
            size = Size(goggleW, goggleH),
            cornerRadius = CornerRadius(goggleH * 0.45f, goggleH * 0.45f),
            style = Stroke(width = eyeDist * 0.22f, join = StrokeJoin.Round)
        )

        // Contorno colorido (azul/amarelo) por cima
        drawRoundRect(
            color = trimColor,
            topLeft = topLeft,
            size = Size(goggleW, goggleH),
            cornerRadius = CornerRadius(goggleH * 0.45f, goggleH * 0.45f),
            style = Stroke(width = 7f, join = StrokeJoin.Round)
        )

        // Lentes transparentes para que os olhos reais da crianca continuem 100% visiveis!
        val lensW = eyeDist * 0.84f
        val lensH = eyeDist * 0.62f
        val leftLensPos = Offset(center.x - eyeDist * 0.50f - lensW / 2f, center.y - lensH / 2f)
        val rightLensPos = Offset(center.x + eyeDist * 0.50f - lensW / 2f, center.y - lensH / 2f)

        drawOval(color = lensTint, topLeft = leftLensPos, size = Size(lensW, lensH))
        drawOval(color = frameColor, topLeft = leftLensPos, size = Size(lensW, lensH), style = Stroke(width = 10f))
        drawOval(color = trimColor, topLeft = leftLensPos, size = Size(lensW, lensH), style = Stroke(width = 4f))

        drawOval(color = lensTint, topLeft = rightLensPos, size = Size(lensW, lensH))
        drawOval(color = frameColor, topLeft = rightLensPos, size = Size(lensW, lensH), style = Stroke(width = 10f))
        drawOval(color = trimColor, topLeft = rightLensPos, size = Size(lensW, lensH), style = Stroke(width = 4f))

        // Ponte central estilizada entre os dois olhos
        drawLine(
            color = trimColor,
            start = Offset(center.x - eyeDist * 0.10f, center.y),
            end = Offset(center.x + eyeDist * 0.10f, center.y),
            strokeWidth = 10f,
            cap = StrokeCap.Round
        )

        // Detalhe de mini-teia nos cantos da armacao (Homem-Aranha / Spidey)
        if (addWebLines) {
            val leftCorner = Offset(topLeft.x + 12f, center.y)
            val rightCorner = Offset(topLeft.x + goggleW - 12f, center.y)
            for (dy in listOf(-14f, 0f, 14f)) {
                drawLine(Color.White, leftCorner, leftCorner + Offset(-20f, dy), strokeWidth = 3f)
                drawLine(Color.White, rightCorner, rightCorner + Offset(20f, dy), strokeWidth = 3f)
            }
        }

        // Orelhinhas fofas do Batman no topo da testa
        if (addBatEars) {
            val earBaseY = center.y - goggleH * 0.55f
            val earH = eyeDist * 0.85f
            val leftEar = Path().apply {
                moveTo(center.x - eyeDist * 0.92f, earBaseY)
                lineTo(center.x - eyeDist * 1.05f, earBaseY - earH)
                lineTo(center.x - eyeDist * 0.45f, earBaseY - earH * 0.15f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(center.x + eyeDist * 0.92f, earBaseY)
                lineTo(center.x + eyeDist * 1.05f, earBaseY - earH)
                lineTo(center.x + eyeDist * 0.45f, earBaseY - earH * 0.15f)
                close()
            }
            drawPath(leftEar, color = Color(0xEE1A1A1A))
            drawPath(leftEar, color = trimColor, style = Stroke(width = 4f))
            drawPath(rightEar, color = Color(0xEE1A1A1A))
            drawPath(rightEar, color = trimColor, style = Stroke(width = 4f))
        }
    }

    // Garante que a testa nao fique vazia no caso do Batman
    if (addBatEars) {
        drawCircle(
            color = Color(0x33FFD600),
            radius = eyeDist * 0.15f,
            center = Offset(forehead.x, forehead.y)
        )
    }
}

private fun DrawScope.drawHeroGloves(
    hands: List<HandTrackingData>,
    mapper: CoordinateMapper,
    hero: HeroType,
    isGreenPower: Boolean,
    isBigStrong: Boolean
) {
    val gloveColor = when {
        isGreenPower || hero == HeroType.HULK -> Color(0xCC43A047)
        hero == HeroType.SPIDERMAN -> Color(0xCCD50000)
        hero == HeroType.SPIDEY -> Color(0xCCFF1744)
        hero == HeroType.BATMAN -> Color(0xCC212121)
        else -> Color(0xCC1565C0)
    }
    val cuffColor = when {
        isGreenPower || hero == HeroType.HULK -> Color(0xFF76FF03)
        hero == HeroType.SPIDERMAN || hero == HeroType.SPIDEY -> Color(0xFF1565C0)
        hero == HeroType.BATMAN || hero == HeroType.SUPERMAN -> Color(0xFFFFD600)
        else -> Color.White
    }

    hands.forEach { hand ->
        val palm = mapper.map(hand.palmCenter)
        val wrist = mapper.map(hand.wrist)
        val baseRadius = mapper.scaleDistance(hand.handRadius).coerceIn(34f, 110f)
        val radius = if (isBigStrong || hero == HeroType.HULK) baseRadius * 1.38f else baseRadius * 1.05f

        // Luva na palma/mao
        drawCircle(color = gloveColor, radius = radius, center = palm)
        drawCircle(color = cuffColor, radius = radius, center = palm, style = Stroke(width = 7f))

        // Linhas de teia na luva para Homem-Aranha e Spidey
        if ((hero == HeroType.SPIDERMAN || hero == HeroType.SPIDEY) && !isGreenPower) {
            for (i in 0 until 6) {
                val angle = i * Math.PI / 3.0
                drawLine(
                    color = Color(0xAA111111),
                    start = palm,
                    end = Offset(
                        palm.x + (cos(angle) * radius).toFloat(),
                        palm.y + (sin(angle) * radius).toFloat()
                    ),
                    strokeWidth = 3.5f
                )
            }
            drawCircle(color = Color(0x99111111), radius = radius * 0.55f, center = palm, style = Stroke(width = 3f))
        }

        // Bracelete/punho colorido no pulso
        drawCircle(color = cuffColor, radius = radius * 0.42f, center = wrist)
        drawCircle(color = Color.White, radius = radius * 0.18f, center = wrist)
    }
}

/**
 * Desenha uma teia grossa e bem definida saindo da mao em gesto de "rock"
 * e abrindo em formato radial direto na lente da camera!
 */
private fun DrawScope.drawScreenWebSplash(
    shot: WebShotState,
    mapper: CoordinateMapper,
    nowMs: Long
) {
    val elapsed = (nowMs - shot.triggeredAtMs).coerceAtLeast(0L)
    val duration = 1_500f
    val t = (elapsed / duration).coerceIn(0f, 1f)

    // Cresce bem rapido nos primeiros 250ms (impacto na tela) e desaparece suavemente no final
    val expandProgress = (elapsed / 260f).coerceIn(0f, 1f)
    val fadeAlpha = if (t < 0.72f) 1f else ((1f - t) / 0.28f).coerceIn(0f, 1f)

    val origin = mapper.map(shot.origin)
    val impact = mapper.map(shot.target)

    val currentTip = Offset(
        x = origin.x + (impact.x - origin.x) * expandProgress,
        y = origin.y + (impact.y - origin.y) * expandProgress
    )

    // 1. Jato grosso de teia saindo direto da mao ate o vidro da camera (com sombra escura para contraste)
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

    // 2. Teia aberta em 3D "grudada na camera" quando o jato chega na tela
    val webRadius = size.width * 0.44f * expandProgress
    if (webRadius > 20f) {
        val spokes = 10
        val rings = listOf(0.24f, 0.48f, 0.74f, 1.0f)

        // Raios grossos da teia aberta
        for (i in 0 until spokes) {
            val angle = (i * 2.0 * Math.PI / spokes) + 0.18
            val endPt = Offset(
                impact.x + (cos(angle) * webRadius).toFloat(),
                impact.y + (sin(angle) * webRadius).toFloat()
            )
            // Sombra para destacar em qualquer fundo claro ou escuro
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

        // Aneis curvados conectando os raios (teia classica de desenho animado)
        rings.forEach { ringFrac ->
            val r = webRadius * ringFrac
            val webRing = Path()
            for (i in 0 until spokes) {
                val a1 = (i * 2.0 * Math.PI / spokes) + 0.18
                val a2 = ((i + 1) * 2.0 * Math.PI / spokes) + 0.18
                val aMid = (a1 + a2) / 2.0

                val p1 = Offset(impact.x + (cos(a1) * r).toFloat(), impact.y + (sin(a1) * r).toFloat())
                val p2 = Offset(impact.x + (cos(a2) * r).toFloat(), impact.y + (sin(a2) * r).toFloat())
                // Leve curvatura para dentro, igual teia real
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

        // Centro brilhante do impacto na lente
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * fadeAlpha),
            radius = 22f * expandProgress,
            center = impact
        )
    }
}

/**
 * Novo poder: Ficar grande e musculoso!
 * Desenha ombros largos, biceps gigantes estilizados de super-heroi e ondas de superforca.
 */
private fun DrawScope.drawBigMuscularPower(
    pose: PoseTrackingData,
    mapper: CoordinateMapper,
    hero: HeroType,
    isGreen: Boolean,
    pulse: Float
) {
    val muscleFill = if (isGreen) Color(0xCC43A047) else hero.primaryColor.copy(alpha = 0.82f)
    val muscleHighlight = if (isGreen) Color(0xFF76FF03) else hero.accentColor

    val ls = pose.leftShoulder?.let { mapper.map(it) }
    val rs = pose.rightShoulder?.let { mapper.map(it) }
    val le = pose.leftElbow?.let { mapper.map(it) }
    val re = pose.rightElbow?.let { mapper.map(it) }

    val baseSize = if (ls != null && rs != null) {
        hypot((rs.x - ls.x).toDouble(), (rs.y - ls.y).toDouble()).toFloat().coerceIn(110f, 320f)
    } else {
        170f
    }

    // Ombros largos de super-heroi gigante
    listOfNotNull(ls, rs).forEach { shoulder ->
        val r = baseSize * 0.34f * pulse
        drawCircle(color = muscleFill, radius = r, center = shoulder)
        drawCircle(color = muscleHighlight, radius = r, center = shoulder, style = Stroke(width = 8f))
    }

    // Biceps gigantes entre ombro e cotovelo
    if (ls != null && le != null) {
        drawGiantBicep(ls, le, baseSize * 0.32f * pulse, muscleFill, muscleHighlight)
    }
    if (rs != null && re != null) {
        drawGiantBicep(rs, re, baseSize * 0.32f * pulse, muscleFill, muscleHighlight)
    }

    // Ondas de choque/forca ao redor dos bracos
    listOfNotNull(le, re).forEach { elbow ->
        drawCircle(
            color = muscleHighlight.copy(alpha = 0.65f),
            radius = baseSize * 0.45f * pulse,
            center = elbow,
            style = Stroke(width = 9f)
        )
        drawCircle(
            color = muscleHighlight.copy(alpha = 0.35f),
            radius = baseSize * 0.68f * pulse,
            center = elbow,
            style = Stroke(width = 5f)
        )
    }
}

private fun DrawScope.drawGiantBicep(
    shoulder: Offset,
    elbow: Offset,
    bicepRadius: Float,
    fill: Color,
    stroke: Color
) {
    val mid = Offset((shoulder.x + elbow.x) / 2f, (shoulder.y + elbow.y) / 2f - bicepRadius * 0.35f)
    drawCircle(color = fill, radius = bicepRadius, center = mid)
    drawCircle(color = stroke, radius = bicepRadius, center = mid, style = Stroke(width = 7f))
    // Brilho curvo de musculo estilo desenho animado
    drawArc(
        color = Color.White.copy(alpha = 0.7f),
        startAngle = 200f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(mid.x - bicepRadius * 0.7f, mid.y - bicepRadius * 0.7f),
        size = Size(bicepRadius * 1.4f, bicepRadius * 1.4f),
        style = Stroke(width = 6f, cap = StrokeCap.Round)
    )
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

private fun DrawScope.drawSupermanAccessories(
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

    // Aura dourada suave em volta da cabeca (sem cobrir o rosto)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x44FFD600), Color.Transparent),
            center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f),
            radius = faceWidth * 0.95f * pulse
        ),
        radius = faceWidth * 0.95f * pulse,
        center = Offset((leftCheek.x + rightCheek.x) / 2f, (forehead.y + chin.y) / 2f)
    )

    // Emblema de diamante no peito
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

    // Silhueta estilizada de asas de morcego no centro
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

/**
 * Aura verde brilhante ao redor do rosto (sem pintar/esconder o rosto da crianca).
 */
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
        val radius = faceWidth * 0.88f
        val x = forehead.x + (cos(angle) * radius).toFloat()
        val y = forehead.y + (sin(angle) * radius * 0.55f).toFloat()
        drawCircle(color = color, radius = 10f, center = Offset(x, y))
        drawCircle(color = Color.White, radius = 5f, center = Offset(x, y))
    }
}
