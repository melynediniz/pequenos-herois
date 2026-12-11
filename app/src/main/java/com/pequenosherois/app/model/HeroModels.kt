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
        description = "Capa vermelha, emblema no peito e aura heroica"
    ),
    SPIDERMAN(
        displayName = "Homem-Aranha",
        primaryColor = Color(0xFFD50000),
        secondaryColor = Color(0xFF1A237E),
        accentColor = Color(0xFFFFFFFF),
        description = "Máscara com teias, olhos brancos e escudo de aranha"
    ),
    HULK(
        displayName = "Hulk",
        primaryColor = Color(0xFF2E7D32),
        secondaryColor = Color(0xFF6A1B9A),
        accentColor = Color(0xFF76FF03),
        description = "Transformação verde e aura de superforça"
    ),
    SPIDEY(
        displayName = "Spidey",
        primaryColor = Color(0xFFFF1744),
        secondaryColor = Color(0xFF00B0FF),
        accentColor = Color(0xFFFFFFFF),
        description = "Visual alegre com olhos grandes brilhantes"
    )
}

enum class ChewSensitivity(
    val label: String,
    val openThreshold: Float,
    val closeThreshold: Float,
    val requiredCycles: Int
) {
    EASY("Fácil (ideal p/ 3 anos)", 0.14f, 0.08f, 2),
    NORMAL("Normal", 0.19f, 0.10f, 3),
    PRECISE("Precisa", 0.24f, 0.12f, 4)
}

data class ParentSettings(
    val selectedHero: HeroType = HeroType.SPIDEY,
    val powerWebEnabled: Boolean = true,
    val powerFlightEnabled: Boolean = true,
    val powerMuscleGreenEnabled: Boolean = true,
    val timeoutMinutes: Int = 3,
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
    val noseTip: Point2D,
    val mouthCenter: Point2D,
    val faceOutline: List<Point2D>,
    val jawOpenScore: Float
)

data class PoseTrackingData(
    val leftShoulder: Point2D?,
    val rightShoulder: Point2D?,
    val leftElbow: Point2D?,
    val rightElbow: Point2D?,
    val leftWrist: Point2D?,
    val rightWrist: Point2D?
)

data class ActivePowersState(
    val isShootingWeb: Boolean = false,
    val webOriginLeft: Point2D? = null,
    val webOriginRight: Point2D? = null,
    val isFlying: Boolean = false,
    val isFlexingGreen: Boolean = false
)

data class VisionFrameState(
    val imageWidth: Int = 480,
    val imageHeight: Int = 640,
    val face: FaceTrackingData? = null,
    val pose: PoseTrackingData? = null,
    val isChewingNow: Boolean = false,
    val chewDetectedTimestampMs: Long = 0L,
    val activePowers: ActivePowersState = ActivePowersState(),
    val statusMessage: String = "Procurando o rostinho..."
)
