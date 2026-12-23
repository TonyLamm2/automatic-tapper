package com.lammpc.tiktokliker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * The service that actually taps the screen.
 *
 * Android only lets an app tap on other apps through an
 * AccessibilityService with "can perform gestures" turned on,
 * which is why the user has to enable this in Settings once.
 *
 * The loop is a Handler runnable: tap, wait the chosen interval,
 * tap again, until stopLoop() is called.
 */
class LikeAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    private var pendingCandidate: String? = null
    private var pendingCandidateCount = 0

    private val tapRunnable = object : Runnable {
        override fun run() {
            if (!LoopState.isRunning) return
            // Burst rest: after a random 450–600 likes, rest ~20s,
            // then pick a new random target and go again.
            if (LoopState.burstPaused) {
                if (android.os.SystemClock.elapsedRealtime() >= LoopState.burstPauseEndsAtElapsed) {
                    LoopState.burstPaused = false
                    LoopState.burstStartCount = LoopState.tapCount
                    LoopState.burstTarget = (450..600).random()
                } else {
                    handler.postDelayed(this, 500)
                    return
                }
            }
            // Two code paths live in this app, chosen by the mode
            // switch on the app's main screen:
            //  STABLE (v1.4 code): aim at the full screen, watch the
            //    active window — the last known-good behaviour.
            //  EXPERIMENTAL (latest): find TikTok's actual window
            //    (split screen / floating) and aim inside it.
            val experimental = Prefs.experimental(this@LikeAccessibilityService)
            val tikTokWin = if (experimental) findTikTokWindow() else null
            if (!LoopState.promptPending) {
                if (experimental) {
                    checkForStreamerChange(tikTokWin)
                } else {
                    checkForStreamerChangeStable()
                }
            }
            // Tap gate (v1.10): tap ONLY when TikTok is positively
            // in front — never through the notification shade, never
            // into our own app, never when the foreground can't be
            // read. Skipping a beat is fine; the loop reschedules.
            // The streamer checks above still treat systemui and our
            // own package as "don't prompt" — that part is unchanged.
            val activePkg = activeWindowPackage()
            val shouldTap = if (experimental) {
                if (tikTokWin != null) {
                    // Split screen: TikTok is on screen, but the shade
                    // can still cover it — never tap through the shade.
                    activePkg != SYSTEM_UI_PACKAGE
                } else {
                    activePkg != null && activePkg in TIKTOK_PACKAGES &&
                        foregroundLooksLikeTikTok()
                }
            } else {
                activePkg != null && activePkg in TIKTOK_PACKAGES
            }
            if (!LoopState.promptPending && shouldTap) {
                tapOnce(if (experimental) tikTokWin?.second else null)
                if (LoopState.tapCount - LoopState.burstStartCount >= LoopState.burstTarget) {
                    LoopState.burstPaused = true
                    LoopState.burstPauseEndsAtElapsed =
                        android.os.SystemClock.elapsedRealtime() + 20_000
                }
            }
            // If TikTok is not in front, or a prompt is waiting, skip
            // this beat but keep the loop alive.
            handler.postDelayed(this, Prefs.intervalMs(this@LikeAccessibilityService))
        }
    }

    /**
     * Watches for the two signs that she is changing streamers:
     *  1. A different app comes to the front (she left TikTok).
     *  2. The streamer name at the top of the TikTok LIVE changes
     *     (she swiped to someone else). Needs two matching reads in
     *     a row so a flickering label doesn't trigger it.
     * Either one pauses liking and asks the overlay to prompt her.
     */
    /**
     * Finds TikTok's window among all on-screen windows (split-screen
     * included). Returns its root node and its on-screen bounds, or
     * null when no TikTok window is visible at all.
     */
    private fun findTikTokWindow(): Pair<android.view.accessibility.AccessibilityNodeInfo, android.graphics.Rect>? {
        val all = try { windows } catch (e: Exception) { null } ?: return null
        var best: Pair<android.view.accessibility.AccessibilityNodeInfo, android.graphics.Rect>? = null
        var bestArea = -1
        for (window in all) {
            val root = try { window.root } catch (e: Exception) { null } ?: continue
            val pkg = root.packageName?.toString() ?: continue
            if (pkg !in TIKTOK_PACKAGES) continue
            val bounds = android.graphics.Rect()
            window.getBoundsInScreen(bounds)
            val area = bounds.width() * bounds.height()
            if (area > bestArea) {
                bestArea = area
                best = root to bounds
            }
        }
        return best
    }

    private fun checkForStreamerChange(tikTokWin: Pair<android.view.accessibility.AccessibilityNodeInfo, android.graphics.Rect>?) {
        if (tikTokWin == null) {
            // No TikTok window visible anywhere. Only prompt when we can
            // positively see some other app in front; when we simply
            // cannot tell, stay quiet (old fallback behaviour).
            val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return
            val pkg = root.packageName?.toString() ?: return
            if (pkg !in TIKTOK_PACKAGES && pkg != packageName && pkg != "com.android.systemui") {
                LoopState.requestPrompt("You left TikTok.", null)
            }
            return
        }

        val (root, bounds) = tikTokWin
        val name = streamerNameOnScreen(root, bounds) ?: return
        noteStreamerName(name)
    }

    /** The v1.4 (STABLE) streamer check: active window + full screen. */
    private fun checkForStreamerChangeStable() {
        val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg !in TIKTOK_PACKAGES && pkg != packageName && pkg != "com.android.systemui") {
            LoopState.requestPrompt("You left TikTok.", null)
            return
        }
        if (pkg !in TIKTOK_PACKAGES) return
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.getRealMetrics(metrics)
        val screen = android.graphics.Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
        val name = streamerNameOnScreen(root, screen) ?: return
        noteStreamerName(name)
    }

    private fun noteStreamerName(name: String) {
        val baseline = LoopState.baselineStreamer
        if (baseline == null) {
            LoopState.baselineStreamer = name
            return
        }
        if (name == baseline) {
            pendingCandidate = null
            pendingCandidateCount = 0
            return
        }
        if (name == pendingCandidate) {
            pendingCandidateCount++
        } else {
            pendingCandidate = name
            pendingCandidateCount = 1
        }
        if (pendingCandidateCount >= 2) {
            LoopState.requestPrompt("Streamer changed to $name?", name)
            pendingCandidate = null
            pendingCandidateCount = 0
        }
    }

    /**
     * Best-effort read of the streamer name: the first real text near
     * the top of the LIVE window that isn't known TikTok chrome
     * (rankings, buttons, comment box, counters).
     */
    private fun streamerNameOnScreen(
        root: android.view.accessibility.AccessibilityNodeInfo,
        windowBounds: android.graphics.Rect
    ): String? {
        // "Top of the LIVE" means the top of TikTok's window, which in
        // split-screen may start halfway down the screen.
        val topStart = windowBounds.top + 1
        val topLimit = windowBounds.top + (windowBounds.height() * 0.18).toInt()
        var nodesSeen = 0

        fun search(node: android.view.accessibility.AccessibilityNodeInfo?): String? {
            if (node == null || nodesSeen > 300) return null
            nodesSeen++
            val text = node.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                val bounds = android.graphics.Rect()
                node.getBoundsInScreen(bounds)
                if (bounds.top in topStart..topLimit && text.length in 2..40 && !isChromeText(text)) {
                    return text
                }
            }
            for (i in 0 until node.childCount) {
                search(node.getChild(i))?.let { return it }
            }
            return null
        }
        return search(root)
    }

    private fun isChromeText(text: String): Boolean {
        val t = text.lowercase()
        return t == "live" ||
            t.contains("ranking") ||
            t.contains("gallery") ||
            t.contains("join") ||
            t.contains("fest") ||
            t.contains("contribute") ||
            t.all { it.isDigit() || it == '.' || it == 'k' || it == 'm' || it == ',' }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        LoopState.service = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        stopLoop()
        if (LoopState.service === this) LoopState.service = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopLoop()
        if (LoopState.service === this) LoopState.service = null
        super.onDestroy()
    }

    // We do the foreground check from rootInActiveWindow on each tap
    // instead of tracking events; nothing to do here.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    // --- Tap-spot calibration -------------------------------------------
    // Shows a transparent full-screen layer; the next tap anywhere is
    // recorded as the tap spot, stored relative to TikTok's window (so
    // it follows TikTok between full screen and split screen).
    private var calibrationView: android.view.View? = null

    fun startCalibration() {
        if (calibrationView != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val banner = android.widget.TextView(this).apply {
            text = "◎  Tap the exact spot where likes register"
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(android.graphics.Color.argb(200, 0, 0, 0))
            textSize = 18f
            setPadding(24, 24, 24, 24)
        }
        val rootLayout = android.widget.FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            addView(banner)
        }
        rootLayout.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_UP) {
                saveCalibrationPoint(event.rawX, event.rawY)
                try { wm.removeView(rootLayout) } catch (e: Exception) { /* gone */ }
                calibrationView = null
            }
            true
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        )
        try {
            wm.addView(rootLayout, params)
            calibrationView = rootLayout
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Could not start tap-spot setup", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveCalibrationPoint(absX: Float, absY: Float) {
        val win = findTikTokWindow()
        if (win != null) {
            val b = win.second
            val relX = ((absX - b.left) / b.width().toFloat()).coerceIn(0.02f, 0.98f)
            val relY = ((absY - b.top) / b.height().toFloat()).coerceIn(0.02f, 0.98f)
            Prefs.setPosition(this, "Custom (your tap)", relX, relY)
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.getRealMetrics(metrics)
            val relX = (absX / metrics.widthPixels).coerceIn(0.02f, 0.98f)
            val relY = (absY / metrics.heightPixels).coerceIn(0.02f, 0.98f)
            Prefs.setPosition(this, "Custom (your tap)", relX, relY)
        }
        android.widget.Toast.makeText(this, "Tap spot saved ✓", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun startLoop() {
        if (LoopState.isRunning) return
        LoopState.tapCount = 0
        LoopState.burstStartCount = 0
        LoopState.burstTarget = (450..600).random()
        LoopState.burstPaused = false
        LoopState.promptPending = false
        LoopState.baselineStreamer = null
        LoopState.pendingStreamer = null
        pendingCandidate = null
        pendingCandidateCount = 0
        LoopState.isRunning = true
        handler.removeCallbacks(tapRunnable)
        handler.post(tapRunnable)
    }

    fun stopLoop() {
        LoopState.isRunning = false
        LoopState.promptPending = false
        LoopState.burstPaused = false
        handler.removeCallbacks(tapRunnable)
    }

    /** Package of the active (focused) window, or null when unreadable. */
    private fun activeWindowPackage(): String? =
        try {
            rootInActiveWindow?.packageName?.toString()
        } catch (e: Exception) {
            null
        }

    /**
     * Best-effort foreground check.
     *
     * Returns true when the active window is TikTok, system UI, or
     * our own package (none of those should trigger a "left TikTok"
     * prompt). FAILS CLOSED (v1.10): when the active window cannot
     * be read at all, returns false — an unreadable screen means
     * "skip this tap and try again next tick," never "tap anyway."
     * Returns false when some other, identifiable app is in front.
     *
     * Note: the tap gate in the loop is stricter than this — it
     * requires TikTok positively in front (see tapRunnable).
     */
    private fun foregroundLooksLikeTikTok(): Boolean {
        val pkg = activeWindowPackage() ?: return false
        return pkg in TIKTOK_PACKAGES ||
            pkg == packageName ||
            pkg == SYSTEM_UI_PACKAGE
    }

    private fun tapOnce(windowBounds: android.graphics.Rect?) {
        // Aim inside TikTok's window when we know where it is (split
        // screen / floating window); otherwise use the full screen.
        val x: Float
        val y: Float
        if (windowBounds != null && windowBounds.width() > 0 && windowBounds.height() > 0) {
            x = windowBounds.left + Prefs.posX(this) * windowBounds.width()
            y = windowBounds.top + Prefs.posY(this) * windowBounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.getRealMetrics(metrics)
            x = Prefs.posX(this) * metrics.widthPixels
            y = Prefs.posY(this) * metrics.heightPixels
        }

        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, TAP_DURATION_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val sent = dispatchGesture(gesture, null, null)
        if (sent) {
            LoopState.tapCount++
        }
    }

    companion object {
        private const val TAP_DURATION_MS = 50L
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically",   // TikTok (most regions)
            "com.ss.android.ugc.trill"    // TikTok (some regions)
        )
    }
}
