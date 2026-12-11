package com.pequenosherois.app.model

import androidx.compose.ui.graphics.Color

enum class HeroType(
    val displayName: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val description: String
) {
    SUPERMAN(
        displayName = "Superman",
        primaryColor = Color(0xFF1565C0),
        secondaryColor = Color(0xFFD32F2F),
        accentColor = Color(0xFFFFD600),
        description = "Máscara com estrela azul/vermelha, capa vermelha e emblema"
    ),
    SPIDERMAN(
        displayName = "Homem-Aranha",
        primaryColor = Color(0xFFD50000),
        secondaryColor = Color(0xFF1565C0),
        accentColor = Color(0xFFFFFFFF),
        description = "Máscara azul e vermelha com raios + luvas de aranha"
    ),
    SPIDEY(
        displayName = "Spidey",
        primaryColor = Color(0xFFFF1744),
        secondaryColor = Color(0xFF00B0FF),
        accentColor = Color(0xFFFFFFFF),
        description = "Máscara vermelha com teias + luvas vermelhas do Spidey"
    ),
    CAP(
        displayName = "Cap",
        primaryColor = Color(0xFF1E4E9A),
        secondaryColor = Color(0xFFD32F2F),
        accentColor = Color(0xFFFFFFFF),
        description = "Máscara azul com A + escudo grande com estrela na mão"
    ),
    BATMAN(
        displayName = "Batman",
        primaryColor = Color(0xFF212121),
        secondaryColor = Color(0xFF37474F),
        accentColor = Color(0xFFFFD600),
        description = "Máscara preta e amarela com asas, capa preta e emblema"
    ),
    HULK(
        displayName = "Hulk",
        primaryColor = Color(0xFF2E7D32),
        secondaryColor = Color(0xFF6A1B9A),
        accentColor = Color(0xFF76FF03),
        description = "Máscara verde e roxa + luvas verdes do Hulk"
    )
}

enum class ChewSensitivity(
    val label: String,
    val openThreshold: Float,
    val closeThreshold: Float,
    val requiredCycles: Int
) {
    EASY("Fácil", 0.14f, 0.08f, 2),
    NORMAL("Normal", 0.19f, 0.10f, 3),
    PRECISE("Precisa", 0.24f, 0.12f, 4)
}

data class ParentSettings(
    val selectedHero: HeroType = HeroType.SPIDEY,
    val powerWebEnabled: Boolean = true,
    val powerFlightEnabled: Boolean = true,
    val powerMuscleGreenEnabled: Boolean = true,
    val powerBigStrongEnabled: Boolean = true,
    val timeoutSeconds: Int = 180,
    val sensitivity: ChewSensitivity = ChewSensitivity.EASY
)

data class Point2D(val x: Float, val y: Float)

data class FaceTrackingData(
    val forehead: Point2D,
    val chin: Point2D,
    val leftCheek: Point2D,
    val rightCheek: Point2D,
    val leftEyeCenter: Point2D,
    val rightEyeCenter: Point2D,
    val leftEyeOuter: Point2D,
    val rightEyeOuter: Point2D,
    val noseTip: Point2D,
    val mouthCenter: Point2D,
    val jawOpenScore: Float
)

data class HandTrackingData(
    val wrist: Point2D,
    val palmCenter: Point2D,
    val middleTip: Point2D,
    val indexTip: Point2D,
    val pinkyTip: Point2D,
    val fullHandSize: Float,
    val isRockGesture: Boolean
)

data class PoseTrackingData(
    val leftShoulder: Point2D?,
    val rightShoulder: Point2D?,
    val leftElbow: Point2D?,
    val rightElbow: Point2D?,
    val leftWrist: Point2D?,
    val rightWrist: Point2D?
)

data class WebShotState(
    val origin: Point2D,
    val target: Point2D,
    val triggeredAtMs: Long
)

data class ActivePowersState(
    val webShot: WebShotState? = null,
    val isFlying: Boolean = false,
    val isFlexingGreen: Boolean = false,
    val isBigStrong: Boolean = false
)

data class VisionFrameState(
    val imageWidth: Int = 480,
    val imageHeight: Int = 640,
    val face: FaceTrackingData? = null,
    val hands: List<HandTrackingData> = emptyList(),
    val pose: PoseTrackingData? = null,
    val isChewingNow: Boolean = false,
    val chewDetectedTimestampMs: Long = 0L,
    val activePowers: ActivePowersState = ActivePowersState(),
    val statusMessage: String = "Mostre seu rostinho na câmera!"
)
