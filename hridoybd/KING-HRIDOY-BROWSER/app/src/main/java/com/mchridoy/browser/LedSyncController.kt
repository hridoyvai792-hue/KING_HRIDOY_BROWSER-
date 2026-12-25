package com.mchridoy.browser

import android.os.Handler
import android.os.Looper

/**
 * Discrete mutually exclusive LED phases.
 * RED and BLUE can never be ON simultaneously.
 */
enum class LedPhase(val durationMs: Long) {
    RED_ON(500L),
    OFF_AFTER_RED(150L),
    BLUE_ON(500L),
    OFF_AFTER_BLUE(150L);

    fun next(): LedPhase = when (this) {
        RED_ON -> OFF_AFTER_RED
        OFF_AFTER_RED -> BLUE_ON
        BLUE_ON -> OFF_AFTER_BLUE
        OFF_AFTER_BLUE -> RED_ON
    }
}

/**
 * Single centralized animation controller driving all 4 browser panels in lockstep.
 * Uses exactly one Handler/Runnable callback on the main thread to eliminate drift,
 * overlapping CSS/XML animations, duplicate loops, or background leaks.
 */
class LedSyncController(
    private val onPhaseChanged: (LedPhase) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var currentPhase: LedPhase = LedPhase.RED_ON
    private var isRunning: Boolean = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            onPhaseChanged(currentPhase)
            val delayMs = currentPhase.durationMs
            currentPhase = currentPhase.next()
            handler.postDelayed(this, delayMs)
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        currentPhase = LedPhase.RED_ON
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    fun stop() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        // Reset cleanly to ALL OFF when paused/stopped
        onPhaseChanged(LedPhase.OFF_AFTER_BLUE)
    }

    fun release() {
        stop()
        handler.removeCallbacksAndMessages(null)
    }
}
