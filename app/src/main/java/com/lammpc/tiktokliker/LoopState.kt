package com.lammpc.tiktokliker

/**
 * Shared, in-process state for the tap loop.
 * The AccessibilityService does the tapping, the overlay reads this
 * to show the live counter, and the overlay buttons start/stop here.
 *
 * Also holds the "did she change streamers?" prompt state: when the
 * service notices TikTok left the foreground or the streamer name on
 * screen changed, it pauses liking and sets promptPending; the overlay
 * then shows YES (stop) / NO (keep liking) buttons.
 */
object LoopState {
    @Volatile var isRunning: Boolean = false
    @Volatile var tapCount: Int = 0

    /** True while the stop/keep prompt is waiting for an answer. Liking is paused. */
    @Volatile var promptPending: Boolean = false

    /** Why the prompt appeared, shown in the overlay. */
    @Volatile var promptReason: String = ""

    /** Burst rest: after a random 450–600 likes, pause ~20 seconds. */
    @Volatile var burstTarget: Int = 525
    @Volatile var burstStartCount: Int = 0
    @Volatile var burstPaused: Boolean = false
    @Volatile var burstPauseEndsAtElapsed: Long = 0L

    /** Streamer name seen when liking started (or last confirmed with NO). */
    @Volatile var baselineStreamer: String? = null

    /** Streamer name the service thinks she switched to, if any. */
    @Volatile var pendingStreamer: String? = null

    /** Set by LikeAccessibilityService when it connects; null if not enabled. */
    @Volatile var service: LikeAccessibilityService? = null

    fun start() {
        service?.startLoop()
    }

    fun stop() {
        service?.stopLoop()
    }

    /** Called by the service when it detects a likely streamer change. */
    fun requestPrompt(reason: String, newStreamer: String?) {
        if (!isRunning || promptPending) return
        promptPending = true
        promptReason = reason
        pendingStreamer = newStreamer
    }

    /** Called by the overlay's YES / NO buttons. */
    fun answerPrompt(stopLiking: Boolean) {
        if (stopLiking) {
            promptPending = false
            pendingStreamer = null
            service?.stopLoop()
        } else {
            // Keep liking: the new streamer (if any) becomes the baseline.
            pendingStreamer?.let { baselineStreamer = it }
            pendingStreamer = null
            promptPending = false
        }
    }

    val serviceConnected: Boolean get() = service != null
}
