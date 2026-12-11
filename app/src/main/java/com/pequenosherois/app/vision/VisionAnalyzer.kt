package com.pequenosherois.app.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.pequenosherois.app.model.FaceTrackingData
import com.pequenosherois.app.model.ParentSettings
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import com.pequenosherois.app.model.VisionFrameState
import kotlin.math.abs

class VisionAnalyzer(
    context: Context,
    private val getSettings: () -> ParentSettings,
    private val isHeroModeActive: () -> Boolean,
    private val onFrameAnalyzed: (VisionFrameState) -> Unit
) : ImageAnalysis.Analyzer {

    private var faceLandmarker: FaceLandmarker? = null
    private var poseLandmarker: PoseLandmarker? = null
    private val chewingDetector = ChewingDetector()
    private val gestureDetector = GestureDetector()

    private var frameCounter = 0
    private var lastPose: PoseTrackingData? = null
    private var lastChewTimestampMs = 0L

    // Indices do contorno oval do rosto no MediaPipe Face Mesh (478 pontos)
    private val faceOvalIndices = listOf(
        10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288,
        397, 365, 379, 378, 400, 377, 152, 148, 176, 149, 150, 136,
        172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109
    )

    init {
        try {
            val faceBaseOptions = BaseOptions.builder()
                .setModelAssetPath("face_landmarker.task")
                .build()
            val faceOptions = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(faceBaseOptions)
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
            val poseBaseOptions = BaseOptions.builder()
                .setModelAssetPath("pose_landmarker_lite.task")
                .build()
            val poseOptions = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(poseBaseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.4f)
                .setMinPosePresenceConfidence(0.4f)
                .build()
            poseLandmarker = PoseLandmarker.createFromOptions(context, poseOptions)
        } catch (e: Exception) {
            Log.e("VisionAnalyzer", "Erro ao inicializar PoseLandmarker", e)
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

                    // Fallback geometrico usando abertura entre labio superior (13) e inferior (14)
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

                    val outline = faceOvalIndices.map { idx ->
                        Point2D(landmarks[idx].x(), landmarks[idx].y())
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
                        noseTip = Point2D(landmarks[1].x(), landmarks[1].y()),
                        mouthCenter = Point2D(
                            (landmarks[13].x() + landmarks[14].x()) / 2f,
                            (landmarks[13].y() + landmarks[14].y()) / 2f
                        ),
                        faceOutline = outline,
                        jawOpenScore = effectiveJawScore
                    )
                }
            }

            // Roda Pose a cada 2 frames para manter fluidez alta em qualquer celular
            frameCounter++
            if (frameCounter % 2 == 0) {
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
                settings = settings,
                heroModeActive = heroActive,
                nowMs = nowMs
            )

            val status = when {
                faceData == null -> "Mostre seu rostinho na câmera!"
                powers.isFlying -> "VOANDO NO CÉU AZUL!"
                powers.isFlexingGreen -> "SUPER FORÇA VERDE!"
                powers.isShootingWeb -> "TEIA DE HERÓI!"
                isChewingNow -> "Nham nham! Energia de herói!"
                heroActive -> "Modo ${settings.selectedHero.displayName} ativo!"
                else -> "Dê uma mordidinha para virar herói!"
            }

            onFrameAnalyzed(
                VisionFrameState(
                    imageWidth = rotatedMirrored.width,
                    imageHeight = rotatedMirrored.height,
                    face = faceData,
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

    private fun prepareFrontCameraBitmap(source: Bitmap, rotationDegrees: Int): Bitmap {
        val targetMaxDim = 480f
        val scale = (targetMaxDim / maxOf(source.width, source.height)).coerceAtMost(1f)
        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            // Espelha horizontalmente para coincidir com a camera frontal (espelho)
            postScale(-scale, scale)
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun close() {
        try {
            faceLandmarker?.close()
            poseLandmarker?.close()
        } catch (_: Exception) {
        }
    }
}
