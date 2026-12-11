package com.pequenosherois.app.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.pequenosherois.app.model.FaceTrackingData
import com.pequenosherois.app.model.HandTrackingData
import com.pequenosherois.app.model.ParentSettings
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import com.pequenosherois.app.model.VisionFrameState
import kotlin.math.abs
import kotlin.math.hypot

class VisionAnalyzer(
    context: Context,
    private val getSettings: () -> ParentSettings,
    private val isHeroModeActive: () -> Boolean,
    private val onFrameAnalyzed: (VisionFrameState) -> Unit
) : ImageAnalysis.Analyzer {

    private var faceLandmarker: FaceLandmarker? = null
    private var poseLandmarker: PoseLandmarker? = null
    private var handLandmarker: HandLandmarker? = null
    private val chewingDetector = ChewingDetector()
    private val gestureDetector = GestureDetector()

    private var frameCounter = 0
    private var lastPose: PoseTrackingData? = null
    private var lastHands: List<HandTrackingData> = emptyList()
    private var lastChewTimestampMs = 0L

    init {
        try {
            val faceBase = BaseOptions.builder()
                .setModelAssetPath("face_landmarker.task")
                .build()
            val faceOptions = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(faceBase)
                .setRunningMode(RunningMode.IMAGE)
                .setNumFaces(1)
                .setOutputFaceBlendshapes(true)
                .setMinFaceDetectionConfidence(0.4f)
                .setMinFacePresenceConfidence(0.4f)
                .build()
            faceLandmarker = FaceLandmarker.createFromOptions(context, faceOptions)
        } catch (e: Exception) {
            Log.e("VisionAnalyzer", "Erro ao inicializar FaceLandmarker", e)
        }

        try {
            val poseBase = BaseOptions.builder()
                .setModelAssetPath("pose_landmarker_lite.task")
                .build()
            val poseOptions = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(poseBase)
                .setRunningMode(RunningMode.IMAGE)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.4f)
                .setMinPosePresenceConfidence(0.4f)
                .build()
            poseLandmarker = PoseLandmarker.createFromOptions(context, poseOptions)
        } catch (e: Exception) {
            Log.e("VisionAnalyzer", "Erro ao inicializar PoseLandmarker", e)
        }

        try {
            val handBase = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task")
                .build()
            val handOptions = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(handBase)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.4f)
                .setMinHandPresenceConfidence(0.4f)
                .build()
            handLandmarker = HandLandmarker.createFromOptions(context, handOptions)
        } catch (e: Exception) {
            Log.e("VisionAnalyzer", "Erro ao inicializar HandLandmarker", e)
        }
    }

    override fun analyze(imageProxy: ImageProxy) {
        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotatedMirrored = prepareFrontCameraBitmap(
                rawBitmap,
                imageProxy.imageInfo.rotationDegrees
            )
            if (rotatedMirrored != rawBitmap) {
                rawBitmap.recycle()
            }

            val mpImage = BitmapImageBuilder(rotatedMirrored).build()
            val nowMs = System.currentTimeMillis()
            val settings = getSettings()

            var faceData: FaceTrackingData? = null
            var isChewingNow = false

            // 1. Rosto + Mastigacao (todos os frames)
            faceLandmarker?.detect(mpImage)?.let { result ->
                val landmarks = result.faceLandmarks().firstOrNull()
                if (landmarks != null && landmarks.size >= 468) {
                    var jawOpen = 0f
                    val blendshapesOpt = result.faceBlendshapes()
                    if (blendshapesOpt.isPresent) {
                        val categories = blendshapesOpt.get().firstOrNull()
                        val jawCat = categories?.firstOrNull { it.categoryName() == "jawOpen" }
                        if (jawCat != null) {
                            jawOpen = jawCat.score()
                        }
                    }

                    val faceHeight = abs(landmarks[152].y() - landmarks[10].y()).coerceAtLeast(0.05f)
                    val lipGap = abs(landmarks[14].y() - landmarks[13].y()) / faceHeight
                    val effectiveJawScore = maxOf(jawOpen, lipGap * 1.4f)

                    isChewingNow = chewingDetector.process(
                        jawOpenScore = effectiveJawScore,
                        nowMs = nowMs,
                        sensitivity = settings.sensitivity
                    )
                    if (isChewingNow) {
                        lastChewTimestampMs = nowMs
                    }

                    faceData = FaceTrackingData(
                        forehead = Point2D(landmarks[10].x(), landmarks[10].y()),
                        chin = Point2D(landmarks[152].x(), landmarks[152].y()),
                        leftCheek = Point2D(landmarks[234].x(), landmarks[234].y()),
                        rightCheek = Point2D(landmarks[454].x(), landmarks[454].y()),
                        leftEyeCenter = Point2D(
                            (landmarks[33].x() + landmarks[133].x()) / 2f,
                            (landmarks[159].y() + landmarks[145].y()) / 2f
                        ),
                        rightEyeCenter = Point2D(
                            (landmarks[362].x() + landmarks[263].x()) / 2f,
                            (landmarks[386].y() + landmarks[374].y()) / 2f
                        ),
                        leftEyeOuter = Point2D(landmarks[33].x(), landmarks[33].y()),
                        rightEyeOuter = Point2D(landmarks[263].x(), landmarks[263].y()),
                        noseTip = Point2D(landmarks[1].x(), landmarks[1].y()),
                        mouthCenter = Point2D(
                            (landmarks[13].x() + landmarks[14].x()) / 2f,
                            (landmarks[13].y() + landmarks[14].y()) / 2f
                        ),
                        jawOpenScore = effectiveJawScore
                    )
                }
            }

            // 2. Alterna Maos (frames pares) e Pose (frames impares) para manter alta fluidez
            frameCounter++
            if (frameCounter % 2 == 0) {
                handLandmarker?.detect(mpImage)?.let { handResult ->
                    lastHands = handResult.landmarks().mapNotNull { lm ->
                        if (lm.size >= 21) parseHand(lm) else null
                    }
                }
            } else {
                poseLandmarker?.detect(mpImage)?.let { poseResult ->
                    val lm = poseResult.landmarks().firstOrNull()
                    if (lm != null && lm.size >= 17) {
                        fun pt(index: Int): Point2D? {
                            val l = lm[index]
                            val vis = l.visibility().orElse(1f)
                            return if (vis > 0.35f) Point2D(l.x(), l.y()) else null
                        }
                        lastPose = PoseTrackingData(
                            leftShoulder = pt(11),
                            rightShoulder = pt(12),
                            leftElbow = pt(13),
                            rightElbow = pt(14),
                            leftWrist = pt(15),
                            rightWrist = pt(16)
                        )
                    } else {
                        lastPose = null
                    }
                }
            }

            val heroActive = isHeroModeActive() || isChewingNow
            val powers = gestureDetector.detect(
                pose = lastPose,
                hands = lastHands,
                settings = settings,
                heroModeActive = heroActive,
                nowMs = nowMs
            )

            val status = when {
                faceData == null -> "Mostre seu rostinho na câmera!"
                powers.webShot != null -> "THWIP! TEIA NA TELA!"
                powers.isFlying -> "VOANDO NO CÉU AZUL!"
                powers.isBigStrong && powers.isFlexingGreen -> "GIGANTE VERDE SUPER FORTE!"
                powers.isBigStrong -> "SUPER GRANDE E MUSCULOSO!"
                powers.isFlexingGreen -> "SUPER FORÇA VERDE!"
                isChewingNow -> "Nham nham! Energia de herói!"
                heroActive -> "Modo ${settings.selectedHero.displayName} ativo!"
                else -> "Dê uma mordidinha para virar herói!"
            }

            onFrameAnalyzed(
                VisionFrameState(
                    imageWidth = rotatedMirrored.width,
                    imageHeight = rotatedMirrored.height,
                    face = faceData,
                    hands = lastHands,
                    pose = lastPose,
                    isChewingNow = isChewingNow,
                    chewDetectedTimestampMs = lastChewTimestampMs,
                    activePowers = powers,
                    statusMessage = status
                )
            )

            rotatedMirrored.recycle()
        } catch (e: Exception) {
            Log.e("VisionAnalyzer", "Erro ao processar frame", e)
        } finally {
            imageProxy.close()
        }
    }

    private fun parseHand(lm: List<NormalizedLandmark>): HandTrackingData {
        val wrist = Point2D(lm[0].x(), lm[0].y())
        val palmCenter = Point2D(
            (lm[0].x() + lm[5].x() + lm[9].x() + lm[13].x() + lm[17].x()) / 5f,
            (lm[0].y() + lm[5].y() + lm[9].y() + lm[13].y() + lm[17].y()) / 5f
        )
        val middleTip = Point2D(lm[12].x(), lm[12].y())
        val indexTip = Point2D(lm[8].x(), lm[8].y())
        val pinkyTip = Point2D(lm[20].x(), lm[20].y())

        // Mede o tamanho REAL completo da mao identificada (do pulso ate a ponta dos dedos / caixa total)
        var minX = 1f
        var maxX = 0f
        var minY = 1f
        var maxY = 0f
        for (p in lm) {
            if (p.x() < minX) minX = p.x()
            if (p.x() > maxX) maxX = p.x()
            if (p.y() < minY) minY = p.y()
            if (p.y() > maxY) maxY = p.y()
        }
        val boxSpan = maxOf(maxX - minX, maxY - minY)
        val wristToMiddle = dist(wrist, middleTip)
        val wristToIndex = dist(wrist, indexTip)
        val fullHandSize = maxOf(boxSpan, wristToMiddle, wristToIndex).coerceAtLeast(0.08f)

        // Gesto de "rock" (Homem-Aranha): indicador + mindinho esticados, medio + anelar dobrados
        val indexExtended = dist(wrist, Point2D(lm[8].x(), lm[8].y())) >
            dist(wrist, Point2D(lm[6].x(), lm[6].y())) * 1.12f
        val pinkyExtended = dist(wrist, Point2D(lm[20].x(), lm[20].y())) >
            dist(wrist, Point2D(lm[18].x(), lm[18].y())) * 1.10f
        val middleCurled = dist(wrist, Point2D(lm[12].x(), lm[12].y())) <
            dist(wrist, Point2D(lm[10].x(), lm[10].y())) * 1.05f
        val ringCurled = dist(wrist, Point2D(lm[16].x(), lm[16].y())) <
            dist(wrist, Point2D(lm[14].x(), lm[14].y())) * 1.05f

        val isRock = indexExtended && pinkyExtended && middleCurled && ringCurled

        return HandTrackingData(
            wrist = wrist,
            palmCenter = palmCenter,
            middleTip = middleTip,
            indexTip = indexTip,
            pinkyTip = pinkyTip,
            fullHandSize = fullHandSize,
            isRockGesture = isRock
        )
    }

    private fun dist(a: Point2D, b: Point2D): Float {
        return hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
    }

    private fun prepareFrontCameraBitmap(source: Bitmap, rotationDegrees: Int): Bitmap {
        val targetMaxDim = 480f
        val scale = (targetMaxDim / maxOf(source.width, source.height)).coerceAtMost(1f)
        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            postScale(-scale, scale)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun close() {
        try {
            faceLandmarker?.close()
            poseLandmarker?.close()
            handLandmarker?.close()
        } catch (_: Exception) {
        }
    }
}
