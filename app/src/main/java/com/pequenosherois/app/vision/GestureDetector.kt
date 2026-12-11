package com.pequenosherois.app.vision

import com.pequenosherois.app.model.ActivePowersState
import com.pequenosherois.app.model.ParentSettings
import com.pequenosherois.app.model.Point2D
import com.pequenosherois.app.model.PoseTrackingData
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Identifica os gestos corporais que disparam poderes de super-heroi:
 * 1) Voo: bracos esticados abertos (aviao) ou erguidos para cima.
 * 2) Muque (Ficar Verde): cotovelos levantados e pulsos dobrados perto dos ombros.
 * 3) Teia das maos: pulso/mao estendido a frente ou para os lados na altura do peito/ombro.
 */
class GestureDetector {

    private var lastFlightMs = 0L
    private var lastMuscleMs = 0L
    private var lastWebMs = 0L

    fun detect(
        pose: PoseTrackingData?,
        settings: ParentSettings,
        heroModeActive: Boolean,
        nowMs: Long
    ): ActivePowersState {
        if (!heroModeActive || pose == null) {
            return ActivePowersState()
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

        // 1. MUQUE DE BRACO (Ficar Verde):
        // Cotovelos abertos/elevados e pulsos dobrados proximos aos ombros/cabeca
        var flexingNow = false
        if (settings.powerMuscleGreenEnabled) {
            val leftFlex = isArmFlexed(ls, le, lw, shoulderWidth)
            val rightFlex = isArmFlexed(rs, re, rw, shoulderWidth)
            if (leftFlex || rightFlex) {
                flexingNow = true
                lastMuscleMs = nowMs
            }
        }
        val isFlexingGreen = settings.powerMuscleGreenEnabled &&
            (flexingNow || (lastMuscleMs > 0L && nowMs - lastMuscleMs < 1_800L))

        // 2. VOO (Ceu Azul):
        // Bracos esticados para cima (Superman) OU abertos bem largos para os lados
        var flyingNow = false
        if (settings.powerFlightEnabled && !flexingNow) {
            val leftUp = ls != null && lw != null && lw.y < ls.y - shoulderWidth * 0.55f
            val rightUp = rs != null && rw != null && rw.y < rs.y - shoulderWidth * 0.55f
            val armsWide = ls != null && rs != null && lw != null && rw != null &&
                abs(lw.x - rw.x) > shoulderWidth * 2.15f &&
                abs(lw.y - ls.y) < shoulderWidth * 0.9f &&
                abs(rw.y - rs.y) < shoulderWidth * 0.9f

            if ((leftUp && rightUp) || armsWide) {
                flyingNow = true
                lastFlightMs = nowMs
            }
        }
        val isFlying = settings.powerFlightEnabled &&
            (flyingNow || (lastFlightMs > 0L && nowMs - lastFlightMs < 2_200L))

        // 3. TEIA SAINDO DAS MAOS:
        // Quando qualquer pulso sobe para a area visivel da camera (acima da linha baixa dos ombros)
        // sem estar em pose de muque.
        var webLeft: Point2D? = null
        var webRight: Point2D? = null
        if (settings.powerWebEnabled && !flexingNow) {
            if (lw != null && ls != null && lw.y < ls.y + shoulderWidth * 0.45f) {
                val distShoulderWrist = hypot((lw.x - ls.x).toDouble(), (lw.y - ls.y).toDouble()).toFloat()
                if (distShoulderWrist > shoulderWidth * 0.55f) {
                    webLeft = lw
                }
            }
            if (rw != null && rs != null && rw.y < rs.y + shoulderWidth * 0.45f) {
                val distShoulderWrist = hypot((rw.x - rs.x).toDouble(), (rw.y - rs.y).toDouble()).toFloat()
                if (distShoulderWrist > shoulderWidth * 0.55f) {
                    webRight = rw
                }
            }
            if (webLeft != null || webRight != null) {
                lastWebMs = nowMs
            }
        }
        val isShootingWeb = settings.powerWebEnabled &&
            (webLeft != null || webRight != null || (lastWebMs > 0L && nowMs - lastWebMs < 900L))

        return ActivePowersState(
            isShootingWeb = isShootingWeb,
            webOriginLeft = webLeft,
            webOriginRight = webRight,
            isFlying = isFlying,
            isFlexingGreen = isFlexingGreen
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
        val wristAboveElbow = wrist.y < elbow.y - shoulderWidth * 0.12f
        val wristNearShoulder = hypot(
            (wrist.x - shoulder.x).toDouble(),
            (wrist.y - shoulder.y).toDouble()
        ).toFloat() < shoulderWidth * 0.95f
        val elbowOut = abs(elbow.x - shoulder.x) > shoulderWidth * 0.35f
        return elbowRaised && wristAboveElbow && wristNearShoulder && elbowOut
    }
}
