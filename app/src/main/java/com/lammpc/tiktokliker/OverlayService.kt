package com.lammpc.tiktokliker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Draws the small floating control panel over TikTok:
 * a Start button, a Stop button, and a live tap counter.
 * Requires the "display over other apps" permission.
 */
class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var counterView: TextView? = null
    private var statusView: TextView? = null
    private var startButton: Button? = null
    private var stopButton: Button? = null
    private var promptBox: LinearLayout? = null
    private var promptText: TextView? = null
    private var calibButtonRef: Button? = null
    private var modeView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private val refreshRunnable = object : Runnable {
        override fun run() {
            counterView?.text = "Likes sent: ${LoopState.tapCount}"
            val exp = Prefs.experimental(this@OverlayService)
            modeView?.text = if (exp) "Mode: EXPERIMENTAL (v${Prefs.EXPERIMENTAL_VERSION})" else "Mode: STABLE (v${Prefs.STABLE_VERSION})"
            calibButtonRef?.visibility = if (exp) View.VISIBLE else View.GONE
            val running = LoopState.isRunning && LoopState.serviceConnected
            // The streamer-change prompt takes over the panel while it waits.
            if (LoopState.promptPending) {
                promptBox?.visibility = View.VISIBLE
                promptText?.text = "${LoopState.promptReason}\nStop liking now?"
                statusView?.text = "❓ PAUSED — answer below"
                statusView?.setTextColor(Color.YELLOW)
                handler.postDelayed(this, 250)
                return
            }
            promptBox?.visibility = View.GONE
            val restSecondsLeft = ((LoopState.burstPauseEndsAtElapsed -
                android.os.SystemClock.elapsedRealtime()) / 1000).toInt().coerceAtLeast(0)
            statusView?.text = when {
                !LoopState.serviceConnected -> "Turn on Accessibility first (see app)"
                LoopState.burstPaused -> "⏸ Resting… ${restSecondsLeft}s"
                LoopState.isRunning -> "● LIKING NOW"
                else -> "○ Stopped"
            }
            statusView?.setTextColor(
                when {
                    !LoopState.serviceConnected -> Color.YELLOW
                    LoopState.burstPaused -> Color.CYAN
                    LoopState.isRunning -> Color.GREEN
                    else -> Color.WHITE
                }
            )
            // Buttons mirror the state, so it's obvious at a glance which
            // one applies: the live action is bright, the other is greyed
            // out and can't be tapped.
            startButton?.apply {
                isEnabled = !running
                alpha = if (running) 0.4f else 1.0f
                text = if (running) "♥  LIKING…" else "▶  START LIKING"
            }
            stopButton?.apply {
                isEnabled = running
                alpha = if (running) 1.0f else 0.4f
                text = if (running) "■  STOP LIKING" else "■  STOP"
            }
            handler.postDelayed(this, 250)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        showOverlay()
        handler.post(refreshRunnable)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshRunnable)
        LoopState.stop()
        overlayView?.let {
            try { windowManager?.removeView(it) } catch (e: Exception) { /* already gone */ }
        }
        overlayView = null
        super.onDestroy()
    }

    private fun startAsForeground() {
        val channelId = "like_loop"
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Like Loop controls", NotificationManager.IMPORTANCE_LOW)
        )
        val notification: Notification = Notification.Builder(this, channelId)
            .setContentTitle("TikTok Like Loop")
            .setContentText("Floating Start / Stop controls are showing.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun showOverlay() {
        windowManager = getSystemService(WindowManager::class.java)

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.argb(225, 32, 32, 32))
        }

        // Layout params first, so the drag handle can move them.
        val saved = getSharedPreferences("overlay_pos", MODE_PRIVATE)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = saved.getInt("x", -1)
            y = saved.getInt("y", dp(120))
        }

        // Drag handle: press and drag this bar to move the whole panel.
        // The panel remembers where it was left (overlay_pos prefs).
        val dragHandle = TextView(this).apply {
            text = "⠿  Drag here to move  ⠿"
            setTextColor(Color.LTGRAY)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
            setOnTouchListener(object : View.OnTouchListener {
                private var startX = 0
                private var startY = 0
                private var startTouchX = 0f
                private var startTouchY = 0f

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = params.x
                            startY = params.y
                            startTouchX = event.rawX
                            startTouchY = event.rawY
                        }
                        MotionEvent.ACTION_MOVE -> {
                            params.x = startX + (event.rawX - startTouchX).toInt()
                            params.y = startY + (event.rawY - startTouchY).toInt()
                            try { windowManager?.updateViewLayout(layout, params) } catch (e: Exception) { /* view gone */ }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            saved.edit().putInt("x", params.x).putInt("y", params.y).apply()
                        }
                    }
                    return true
                }
            })
        }

        statusView = TextView(this).apply {
            text = "Stopped"
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        counterView = TextView(this).apply {
            text = "Likes sent: 0"
            setTextColor(Color.WHITE)
            textSize = 18f
        }
        startButton = Button(this).apply {
            text = "▶  START LIKING"
            textSize = 17f
            setOnClickListener { LoopState.start() }
        }
        stopButton = Button(this).apply {
            text = "■  STOP"
            textSize = 17f
            isEnabled = false
            alpha = 0.4f
            setOnClickListener { LoopState.stop() }
        }
        modeView = TextView(this).apply {
            text = "Mode: STABLE (v1.4)"
            setTextColor(Color.LTGRAY)
            textSize = 13f
        }
        val calibButton = Button(this).apply {
            text = "◎  Set tap spot"
            textSize = 14f
            setOnClickListener {
                val svc = LoopState.service
                if (svc != null) {
                    svc.startCalibration()
                } else {
                    android.widget.Toast.makeText(
                        this@OverlayService,
                        "Turn on Accessibility first (see app)",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        val closeButton = Button(this).apply {
            text = "Hide controls"
            textSize = 13f
            setOnClickListener { stopSelf() }
        }

        // Streamer-change prompt: hidden until the service pauses liking
        // and asks. YES stops the loop; NO keeps liking (the new streamer,
        // if that is what changed, becomes the one being watched).
        promptText = TextView(this).apply {
            setTextColor(Color.YELLOW)
            textSize = 16f
        }
        val yesButton = Button(this).apply {
            text = "YES — STOP LIKING"
            textSize = 16f
            setOnClickListener { LoopState.answerPrompt(true) }
        }
        val noButton = Button(this).apply {
            text = "NO — KEEP LIKING"
            textSize = 16f
            setOnClickListener { LoopState.answerPrompt(false) }
        }
        promptBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(promptText)
            addView(yesButton)
            addView(noButton)
        }

        calibButtonRef = calibButton
        layout.addView(dragHandle)
        layout.addView(statusView)
        layout.addView(counterView)
        layout.addView(modeView)
        layout.addView(startButton)
        layout.addView(stopButton)
        layout.addView(promptBox)
        layout.addView(calibButton)
        layout.addView(closeButton)
        overlayView = layout

        windowManager?.addView(layout, params)
        if (params.x < 0) {
            // First run: park it at the top-right, like before.
            layout.post {
                params.x = resources.displayMetrics.widthPixels - layout.width - dp(8)
                try { windowManager?.updateViewLayout(layout, params) } catch (e: Exception) { /* view gone */ }
            }
        }
    }

    companion object {
        private const val NOTIF_ID = 1
    }
}
