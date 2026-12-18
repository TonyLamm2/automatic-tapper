package com.lammpc.tiktokliker

import android.content.Context

/** Simple SharedPreferences wrapper for the tap settings. */
object Prefs {
    private const val FILE = "settings"
    private const val KEY_INTERVAL = "interval_ms"
    private const val KEY_POS_X = "pos_x"
    private const val KEY_POS_Y = "pos_y"
    private const val KEY_POS_NAME = "pos_name"
    private const val KEY_MODE = "code_mode"

    const val MODE_STABLE = "stable"
    const val MODE_EXPERIMENTAL = "experimental"

    /** Version labels shown on the startup screen. */
    const val STABLE_VERSION = "1.4"
    const val EXPERIMENTAL_VERSION = "1.9"
    const val AUTHOR = "by Tony Lamm"

    /** Which code path runs: STABLE = the v1.4 code, EXPERIMENTAL = latest. */
    fun mode(context: Context): String =
        prefs(context).getString(KEY_MODE, MODE_STABLE) ?: MODE_STABLE

    fun setMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_MODE, mode).apply()
    }

    fun experimental(context: Context): Boolean = mode(context) == MODE_EXPERIMENTAL

    const val DEFAULT_INTERVAL_MS = 500L
    const val MIN_INTERVAL_MS = 300L
    const val MAX_INTERVAL_MS = 2000L
    const val STEP_INTERVAL_MS = 100L

    // Position presets, as fractions of the screen size (0.0 - 1.0).
    // RIGHT: where a tap lands as a "like" on a TikTok LIVE without
    // hitting the comment box or the right-hand button column dead-on.
    const val RIGHT_X = 0.85f
    const val RIGHT_Y = 0.55f
    const val CENTER_X = 0.50f
    const val CENTER_Y = 0.55f

    fun intervalMs(context: Context): Long =
        prefs(context).getLong(KEY_INTERVAL, DEFAULT_INTERVAL_MS)
            .coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)

    fun setIntervalMs(context: Context, value: Long) {
        prefs(context).edit()
            .putLong(KEY_INTERVAL, value.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS))
            .apply()
    }

    fun posX(context: Context): Float =
        prefs(context).getFloat(KEY_POS_X, RIGHT_X)

    fun posY(context: Context): Float =
        prefs(context).getFloat(KEY_POS_Y, RIGHT_Y)

    fun posName(context: Context): String =
        prefs(context).getString(KEY_POS_NAME, "Right side") ?: "Right side"

    fun setPosition(context: Context, name: String, x: Float, y: Float) {
        prefs(context).edit()
            .putString(KEY_POS_NAME, name)
            .putFloat(KEY_POS_X, x)
            .putFloat(KEY_POS_Y, y)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
