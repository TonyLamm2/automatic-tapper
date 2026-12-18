package com.lammpc.tiktokliker

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The one setup screen. Big text, big buttons, in order:
 *  1. Turn on Accessibility
 *  2. Allow floating controls
 *  3. Show the floating controls
 *  Then speed and tap-position settings.
 */
class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var intervalView: TextView
    private lateinit var positionView: TextView
    private lateinit var modeView: TextView
    private var pendingMode: String = Prefs.MODE_STABLE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        fun heading(text: String) = TextView(this).apply {
            this.text = text
            textSize = 26f
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        fun body(text: String) = TextView(this).apply {
            this.text = text
            textSize = 17f
            setPadding(0, dp(6), 0, dp(6))
        }
        fun bigButton(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text
            textSize = 19f
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener { action() }
        }

        column.addView(heading("TikTok Like Loop"))
        column.addView(body(
            "This app taps the screen over and over while you watch a TikTok LIVE, " +
            "so likes keep going without you tapping. Set it up once with the two " +
            "buttons below, in order."
        ))

        statusView = body("")
        column.addView(statusView)

        // --- Version mode: one app, two code paths inside -------------
        // STABLE runs the v1.4 code; EXPERIMENTAL runs the latest code.
        // The switch is just a setting — flipping it never reinstalls
        // anything and never touches the Android setup.
        pendingMode = Prefs.mode(this)
        column.addView(heading("Which version?"))
        modeView = body("")
        column.addView(modeView)
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val stableBtn = Button(this).apply {
            text = "Stable (v1.4)"
            textSize = 17f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { pendingMode = Prefs.MODE_STABLE; refresh() }
        }
        val expBtn = Button(this).apply {
            text = "Experimental (v${Prefs.EXPERIMENTAL_VERSION})"
            textSize = 17f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { pendingMode = Prefs.MODE_EXPERIMENTAL; refresh() }
        }
        modeRow.addView(stableBtn)
        modeRow.addView(expBtn)
        column.addView(modeRow)
        column.addView(bigButton("OK") { applyMode(pendingMode) })
        column.addView(body(
            "Stable is the version that works. Experimental is the newest " +
            "code. You can flip any time — nothing to reinstall."
        ))

        column.addView(bigButton("1.  Turn on Accessibility") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        column.addView(body(
            "In that list, tap \"Installed apps\" (or \"Installed services\"), tap " +
            "\"TikTok Like Loop\", and turn it ON."
        ))

        column.addView(bigButton("2.  Allow floating controls") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        })
        column.addView(body(
            "Turn ON \"Allow display over other apps\" so the Start / Stop " +
            "buttons can float over TikTok."
        ))

        column.addView(bigButton("3.  Show floating controls") {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(this)
            ) {
                startService(Intent(this, OverlayService::class.java))
            } else {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        })
        column.addView(body(
            "Then open TikTok, go into the LIVE, and tap START LIKING on the " +
            "little floating panel. Tap STOP when you're done."
        ))

        column.addView(heading("Tap speed"))
        intervalView = body("")
        column.addView(intervalView)
        val speedRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val slower = Button(this).apply {
            text = "—  Slower"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                Prefs.setIntervalMs(this@MainActivity, Prefs.intervalMs(this@MainActivity) + Prefs.STEP_INTERVAL_MS)
                refresh()
            }
        }
        val faster = Button(this).apply {
            text = "Faster  +"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                Prefs.setIntervalMs(this@MainActivity, Prefs.intervalMs(this@MainActivity) - Prefs.STEP_INTERVAL_MS)
                refresh()
            }
        }
        speedRow.addView(slower)
        speedRow.addView(faster)
        column.addView(speedRow)
        column.addView(body(
            "Slower is gentler. TikTok limits how many likes count, so the " +
            "fastest setting does not always mean more likes."
        ))

        column.addView(heading("Where it taps"))
        positionView = body("")
        column.addView(positionView)
        val posRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val rightBtn = Button(this).apply {
            text = "Right side"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                Prefs.setPosition(this@MainActivity, "Right side", Prefs.RIGHT_X, Prefs.RIGHT_Y)
                refresh()
            }
        }
        val centerBtn = Button(this).apply {
            text = "Center"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                Prefs.setPosition(this@MainActivity, "Center", Prefs.CENTER_X, Prefs.CENTER_Y)
                refresh()
            }
        }
        posRow.addView(rightBtn)
        posRow.addView(centerBtn)
        column.addView(posRow)
        column.addView(body(
            "Try \"Right side\" first. If likes don't appear, try \"Center\"."
        ))
        column.addView(bigButton("◎  Set tap spot by tapping it") {
            val svc = LoopState.service
            if (svc != null) {
                svc.startCalibration()
                android.widget.Toast.makeText(
                    this,
                    "Now switch to the TikTok LIVE and tap the spot where likes register",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            } else {
                android.widget.Toast.makeText(
                    this,
                    "Turn on Accessibility first (step 1)",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        })
        column.addView(body(
            "Best way: while watching a LIVE (full screen or split screen), " +
            "tap \"◎ Set tap spot\" on the little floating panel instead, then " +
            "tap the exact spot on the video where a tap gives a like. The app " +
            "remembers that spot. You can redo it any time the layout changes."
        ))

        setContentView(ScrollView(this).apply { addView(column) })
        refresh()
        showStartupModePicker()
    }

    private fun applyMode(mode: String) {
        Prefs.setMode(this, mode)
        pendingMode = mode
        // A mode flip mid-run would be chaos; stop the loop so the
        // next START runs the chosen code path from a clean state.
        if (LoopState.isRunning) LoopState.service?.stopLoop()
        android.widget.Toast.makeText(
            this,
            if (mode == Prefs.MODE_EXPERIMENTAL) "Running EXPERIMENTAL (v${Prefs.EXPERIMENTAL_VERSION})"
            else "Running STABLE (v${Prefs.STABLE_VERSION})",
            android.widget.Toast.LENGTH_SHORT
        ).show()
        refresh()
    }

    /**
     * On every app launch: ask "Experimental — yes or no?" and give it
     * 3 seconds. If nobody answers, OK presses itself and the app
     * carries on with the last-used mode (Stable the very first time).
     */
    private fun showStartupModePicker() {
        val handler = android.os.Handler(mainLooper)
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(8))
        }
        val question = TextView(this).apply {
            text = "Use the EXPERIMENTAL version?"
            textSize = 20f
        }
        val versionsView = TextView(this).apply {
            text = "Stable version: ${Prefs.STABLE_VERSION}\n" +
                "Experimental version: ${Prefs.EXPERIMENTAL_VERSION}\n" +
                Prefs.AUTHOR
            textSize = 16f
            setPadding(0, dp(8), 0, 0)
        }
        val nowView = TextView(this).apply {
            text = "Right now: " +
                if (Prefs.mode(this@MainActivity) == Prefs.MODE_EXPERIMENTAL) {
                    "EXPERIMENTAL (v${Prefs.EXPERIMENTAL_VERSION})"
                } else {
                    "STABLE (v${Prefs.STABLE_VERSION})"
                }
            textSize = 16f
            setPadding(0, dp(8), 0, 0)
        }
        val countdownView = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(8), 0, dp(8))
        }
        box.addView(question)
        box.addView(versionsView)
        box.addView(nowView)
        box.addView(countdownView)

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(box)
            .setCancelable(false)
            .create()

        var secondsLeft = 3
        var done = false
        lateinit var ticker: Runnable
        fun finish(mode: String) {
            if (done) return
            done = true
            handler.removeCallbacks(ticker)
            if (dialog.isShowing) dialog.dismiss()
            applyMode(mode)
        }
        ticker = object : Runnable {
            override fun run() {
                if (done) return
                if (secondsLeft <= 0) {
                    finish(Prefs.mode(this@MainActivity))
                    return
                }
                countdownView.text = "OK presses itself in ${secondsLeft}…"
                secondsLeft--
                handler.postDelayed(this, 1000)
            }
        }

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val yesBtn = Button(this).apply {
            text = "YES — Experimental"
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { finish(Prefs.MODE_EXPERIMENTAL) }
        }
        val noBtn = Button(this).apply {
            text = "NO — Stable"
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { finish(Prefs.MODE_STABLE) }
        }
        btnRow.addView(yesBtn)
        btnRow.addView(noBtn)
        box.addView(btnRow)

        dialog.show()
        ticker.run()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) refresh()
    }

    private fun refresh() {
        val accessibilityOn = isAccessibilityEnabled()
        val overlayOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            Settings.canDrawOverlays(this)
        statusView.text =
            "Accessibility: ${if (accessibilityOn) "ON ✓" else "not on yet"}\n" +
            "Floating controls: ${if (overlayOn) "allowed ✓" else "not allowed yet"}"
        if (::modeView.isInitialized) {
            val current = Prefs.mode(this)
            modeView.text =
                "Running now: " +
                (if (current == Prefs.MODE_EXPERIMENTAL) "EXPERIMENTAL (v${Prefs.EXPERIMENTAL_VERSION})" else "STABLE (v${Prefs.STABLE_VERSION})") +
                "\nSelected: " +
                (if (pendingMode == Prefs.MODE_EXPERIMENTAL) "Experimental (v${Prefs.EXPERIMENTAL_VERSION})" else "Stable (v${Prefs.STABLE_VERSION})") +
                " — tap OK to use it\n" + Prefs.AUTHOR
        }
        val ms = Prefs.intervalMs(this)
        intervalView.text = "Now: one tap every ${ms / 1000.0} seconds (${ms} ms)"
        positionView.text = "Now: ${Prefs.posName(this)}"
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, LikeAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any {
            ComponentName.unflattenFromString(it) == expected
        }
    }
}
