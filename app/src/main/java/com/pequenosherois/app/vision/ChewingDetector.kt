package com.pequenosherois.app.vision

import com.pequenosherois.app.model.ChewSensitivity

class ChewingDetector {

    private var wasMouthOpen = false
    private val cycleTimestamps = ArrayDeque<Long>()
    private var lastChewConfirmedMs = 0L

    fun process(jawOpenScore: Float, nowMs: Long, sensitivity: ChewSensitivity): Boolean {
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

        return (nowMs - lastChewConfirmedMs) < 1_800L && lastChewConfirmedMs > 0L
    }
}
