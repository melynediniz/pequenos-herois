package com.pequenosherois.app.vision

import com.pequenosherois.app.model.ActivePowersState
import com.pequenosherois.app.model.HandTrackingData
import com.pequenosherois.app.model.ParentSettings
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import com.pequenosherois.app.model.WebShotState
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Detecta os 4 poderes ativados por gestos (somente quando o Modo Heroi esta ativo):
 * 1) Teia na tela: gesto de "rock" (indicador + mindinho esticados, medio + anelar dobrados).
 * 2) Voo (Ceu Azul): bracos esticados para cima ou abertos para os lados.
 * 3) Ficar verde no muque: bracos flexionados fazendo muque.
 * 4) Ficar grande e musculoso: bracos flexionados fazendo muque.
 */
class GestureDetector {

    private var lastFlightMs = 0L
    private var lastMuscleMs = 0L
    private var activeWebShot: WebShotState? = null
    private var lastRockTriggerMs = 0L

    fun detect(
        pose: PoseTrackingData?,
        hands: List<HandTrackingData>,
        settings: ParentSettings,
        heroModeActive: Boolean,
        nowMs: Long
    ): ActivePowersState {
        if (!heroModeActive) {
            activeWebShot = null
            return ActivePowersState()
        }

        // 1. TEIA LANCADA NA CAMERA (apenas no gesto de "rock" com a mao)
        if (settings.powerWebEnabled) {
            val rockHand = hands.firstOrNull { it.isRockGesture }
            if (rockHand != null && (nowMs - lastRockTriggerMs > 650L)) {
                lastRockTriggerMs = nowMs
                // Alvo levemente deslocado em direcao ao centro/topo da tela ("grudado na lente")
                val targetX = (rockHand.palmCenter.x * 0.45f + 0.5f * 0.55f).coerceIn(0.22f, 0.78f)
                val targetY = (rockHand.palmCenter.y * 0.40f + 0.36f * 0.60f).coerceIn(0.20f, 0.65f)
                activeWebShot = WebShotState(
                    origin = rockHand.palmCenter,
                    target = Point2D(targetX, targetY),
                    triggeredAtMs = nowMs
                )
            } else if (rockHand != null && activeWebShot != null) {
                // Atualiza a origem da teia acompanhando a mao enquanto o disparo esta ativo
                activeWebShot = activeWebShot?.copy(origin = rockHand.palmCenter)
            }

            // Mantem a teia aberta na tela por 1.5 segundo apos o gesto
            if (activeWebShot != null && (nowMs - activeWebShot!!.triggeredAtMs) > 1_500L) {
                activeWebShot = null
            }
        } else {
            activeWebShot = null
        }

        if (pose == null) {
            return ActivePowersState(webShot = activeWebShot)
        }

        val ls = pose.leftShoulder
        val rs = pose.rightShoulder
        val le = pose.leftElbow
        val re = pose.rightElbow
        val lw = pose.leftWrist
        val rw = pose.rightWrist

        val shoulderWidth = if (ls != null && rs != null) {
            hypot((ls.x - rs.x).toDouble(), (ls.y - rs.y).toDouble()).toFloat().coerceAtLeast(0.12f)
        } else {
            0.25f
        }

        // 2. MUQUE DE BRACO (ativa "Ficar verde" e/ou "Ficar grande e musculoso")
        var flexingNow = false
        if (settings.powerMuscleGreenEnabled || settings.powerBigStrongEnabled) {
            val leftFlex = isArmFlexed(ls, le, lw, shoulderWidth)
            val rightFlex = isArmFlexed(rs, re, rw, shoulderWidth)
            if (leftFlex || rightFlex) {
                flexingNow = true
                lastMuscleMs = nowMs
            }
        }
        val muscleActive = flexingNow || (lastMuscleMs > 0L && nowMs - lastMuscleMs < 2_200L)
        val isFlexingGreen = settings.powerMuscleGreenEnabled && muscleActive
        val isBigStrong = settings.powerBigStrongEnabled && muscleActive

        // 3. VOO (Ceu Azul): bracos esticados para cima ou abertos para os lados
        var flyingNow = false
        if (settings.powerFlightEnabled && !flexingNow) {
            val leftUp = ls != null && lw != null && lw.y < ls.y - shoulderWidth * 0.55f
            val rightUp = rs != null && rw != null && rw.y < rs.y - shoulderWidth * 0.55f
            val armsWide = ls != null && rs != null && lw != null && rw != null &&
                abs(lw.x - rw.x) > shoulderWidth * 2.10f &&
                abs(lw.y - ls.y) < shoulderWidth * 0.90f &&
                abs(rw.y - rs.y) < shoulderWidth * 0.90f

            if ((leftUp && rightUp) || armsWide) {
                flyingNow = true
                lastFlightMs = nowMs
            }
        }
        val isFlying = settings.powerFlightEnabled &&
            (flyingNow || (lastFlightMs > 0L && nowMs - lastFlightMs < 2_200L))

        return ActivePowersState(
            webShot = activeWebShot,
            isFlying = isFlying,
            isFlexingGreen = isFlexingGreen,
            isBigStrong = isBigStrong
        )
    }

    private fun isArmFlexed(
        shoulder: Point2D?,
        elbow: Point2D?,
        wrist: Point2D?,
        shoulderWidth: Float
    ): Boolean {
        if (shoulder == null || elbow == null || wrist == null) return false
        val elbowRaised = elbow.y < shoulder.y + shoulderWidth * 0.45f
        val wristAboveElbow = wrist.y < elbow.y - shoulderWidth * 0.10f
        val wristNearShoulder = hypot(
            (wrist.x - shoulder.x).toDouble(),
            (wrist.y - shoulder.y).toDouble()
        ).toFloat() < shoulderWidth * 1.05f
        val elbowOut = abs(elbow.x - shoulder.x) > shoulderWidth * 0.30f
        return elbowRaised && wristAboveElbow && wristNearShoulder && elbowOut
    }
}
