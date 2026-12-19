package com.example.dpi

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager

data class LiveDisplayInfo(
    val densityDpi: Int,
    val widthPx: Int,
    val heightPx: Int,
    val smallestWidthDp: Int,
    val refreshRateHz: Float,
    val xdpi: Float,
    val ydpi: Float,
    val scaledDensity: Float,
    val deviceModel: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int
)

object DisplayMetricsReader {
    @Suppress("DEPRECATION")
    fun readCurrent(context: Context): LiveDisplayInfo {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val realMetrics = DisplayMetrics()
        val widthPx: Int
        val heightPx: Int
        val refreshRate: Float

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            widthPx = bounds.width()
            heightPx = bounds.height()
            val display = runCatching { context.display }.getOrNull()
            refreshRate = display?.refreshRate ?: 60f
            wm.defaultDisplay?.getRealMetrics(realMetrics)
        } else {
            wm.defaultDisplay?.getRealMetrics(realMetrics)
            widthPx = realMetrics.widthPixels
            heightPx = realMetrics.heightPixels
            refreshRate = wm.defaultDisplay?.refreshRate ?: 60f
        }

        val config = context.resources.configuration
        val dpi = if (config.densityDpi > 0) config.densityDpi else realMetrics.densityDpi.coerceAtLeast(160)
        val smallestWidth = if (config.smallestScreenWidthDp > 0) {
            config.smallestScreenWidthDp
        } else {
            (minOf(widthPx, heightPx) * 160f / dpi).toInt()
        }

        return LiveDisplayInfo(
            densityDpi = dpi,
            widthPx = widthPx.coerceAtLeast(1),
            heightPx = heightPx.coerceAtLeast(1),
            smallestWidthDp = smallestWidth.coerceAtLeast(1),
            refreshRateHz = refreshRate,
            xdpi = realMetrics.xdpi,
            ydpi = realMetrics.ydpi,
            scaledDensity = context.resources.displayMetrics.density,
            deviceModel = Build.MODEL ?: "Android Device",
            manufacturer = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() } ?: "Android",
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun calculateSmallestWidth(widthPx: Int, heightPx: Int, densityDpi: Int): Int {
        if (densityDpi <= 0) return 0
        return ((minOf(widthPx, heightPx) * 160f) / densityDpi).toInt()
    }
}
