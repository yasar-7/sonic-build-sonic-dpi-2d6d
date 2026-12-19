package com.example.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SonicDatabase
import com.example.data.SonicRepository
import com.example.dpi.ShizukuDpiEngine
import com.example.shortcuts.DpiNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight, zero-animation, zero-polling Floating Edge Controller.
 * Disabled by default; immediately releases WindowManager view when stopped.
 */
class FloatingEdgeService : Service() {
    companion object {
        const val EXTRA_ALPHA = "extra_alpha"
        const val EXTRA_SIZE_DP = "extra_size_dp"

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun start(context: Context, alpha: Float = 0.88f, sizeDp: Int = 48) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingEdgeService::class.java).apply {
                putExtra(EXTRA_ALPHA, alpha)
                putExtra(EXTRA_SIZE_DP, sizeDp)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingEdgeService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var panelView: LinearLayout? = null
    private var statusText: TextView? = null
    private var expanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DpiNotificationManager.ensureChannels(this)
        startForeground(DpiNotificationManager.NOTIF_ID_OVERLAY, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val alpha = intent?.getFloatExtra(EXTRA_ALPHA, 0.88f)?.coerceIn(0.3f, 1.0f) ?: 0.88f
        val sizeDp = intent?.getIntExtra(EXTRA_SIZE_DP, 48)?.coerceIn(40, 68) ?: 48
        removeOverlay()
        attachOverlay(alpha, sizeDp)
        return START_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, DpiNotificationManager.CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_qs_gaming)
            .setContentTitle("Sonic Floating Edge Controller")
            .setContentText("Tap to open Sonic DPI settings")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay(alphaVal: Float, sizeDp: Int) {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 420
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            alpha = alphaVal
            gravity = Gravity.CENTER_VERTICAL
        }

        val handleSize = dpToPx(sizeDp)
        val handle = TextView(this).apply {
            text = "DPI"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60A0F18"))
                setStroke(dpToPx(1), Color.parseColor("#00E5FF"))
            }
            layoutParams = LinearLayout.LayoutParams(handleSize, handleSize)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(8))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(14).toFloat()
                setColor(Color.parseColor("#F00A0F18"))
                setStroke(dpToPx(1), Color.parseColor("#3300E5FF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dpToPx(6) }
        }

        val infoLabel = TextView(this).apply {
            text = "Quick Control"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(0, 0, 0, dpToPx(4))
        }
        statusText = infoLabel
        panel.addView(infoLabel)

        val btnGaming = createMiniButton("GAMING", "#00E5FF") {
            triggerMode(isGaming = true)
        }
        val btnNormal = createMiniButton("NORMAL", "#00E676") {
            triggerMode(isGaming = false)
        }
        val btnClose = createMiniButton("HIDE", "#94A3B8") {
            stopSelf()
        }
        panel.addView(btnGaming)
        panel.addView(btnNormal)
        panel.addView(btnClose)
        panelView = panel

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        handle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        expanded = !expanded
                        panel.visibility = if (expanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(handle)
        container.addView(panel)
        rootView = container
        runCatching { wm.addView(container, params) }
    }

    private fun createMiniButton(label: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(colorHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            minHeight = dpToPx(36)
            setPadding(dpToPx(14), dpToPx(6), dpToPx(14), dpToPx(6))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(8).toFloat()
                setColor(Color.parseColor("#1AFFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dpToPx(4) }
            setOnClickListener { onClick() }
        }
    }

    private fun triggerMode(isGaming: Boolean) {
        statusText?.text = if (isGaming) "Applying…" else "Restoring…"
        serviceScope.launch(Dispatchers.IO) {
            val repo = SonicRepository(this@FloatingEdgeService, SonicDatabase.getInstance(this@FloatingEdgeService).sonicDao())
            val settings = repo.getSettingsOnce()
            val backup = repo.getBackupOnce()
            val profiles = repo.getProfilesOnce()
            val selected = profiles.find { it.id == settings.activeProfileId } ?: profiles.firstOrNull { !it.isDefault }
            val result = if (isGaming) {
                ShizukuDpiEngine.applyDensity(this@FloatingEdgeService, selected?.densityDpi ?: 480)
            } else {
                ShizukuDpiEngine.restoreDefault(this@FloatingEdgeService, backup?.originalDensityDpi ?: 409, backup?.resolutionModified ?: false)
            }
            launch(Dispatchers.Main) {
                statusText?.text = if (result.verified) "${result.afterDpi} DPI OK" else "Needs Shizuku"
            }
        }
    }

    private fun removeOverlay() {
        val v = rootView
        if (v != null) {
            runCatching { windowManager?.removeView(v) }
        }
        rootView = null
        panelView = null
        statusText = null
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics).toInt()
}
