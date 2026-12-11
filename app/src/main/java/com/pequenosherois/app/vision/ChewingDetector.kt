package com.pequenosherois.app.vision

import com.pequenosherois.app.model.ChewSensitivity

/**
 * Detecta ciclos ritmicos de mastigacao analisando a abertura da mandibula (jawOpen)
 * ao longo de uma janela recente de tempo.
 */
class ChewingDetector {

    private var wasMouthOpen = false
    private val cycleTimestamps = ArrayDeque<Long>()
    private var lastChewConfirmedMs = 0L

    fun reset() {
        wasMouthOpen = false
        cycleTimestamps.clear()
        lastChewConfirmedMs = 0L
    }

    /**
     * Retorna true se uma mastigacao ativa foi detectada neste instante.
     */
    fun process(jawOpenScore: Float, nowMs: Long, sensitivity: ChewSensitivity): Boolean {
        // Mantem apenas ciclos ocorridos nos ultimos 4.5 segundos
        while (cycleTimestamps.isNotEmpty() && nowMs - cycleTimestamps.first() > 4_500L) {
            cycleTimestamps.removeFirst()
        }

        if (!wasMouthOpen && jawOpenScore >= sensitivity.openThreshold) {
            wasMouthOpen = true
        } else if (wasMouthOpen && jawOpenScore <= sensitivity.closeThreshold) {
            wasMouthOpen = false
            cycleTimestamps.addLast(nowMs)
        }

        if (cycleTimestamps.size >= sensitivity.requiredCycles) {
            lastChewConfirmedMs = nowMs
            return true
        }

        // Mantem estado visual "mastigando agora" por 1.8s apos ultimo ciclo confirmado
        return (nowMs - lastChewConfirmedMs) < 1_800L && lastChewConfirmedMs > 0L
    }
}
