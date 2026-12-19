package com.example.gaming

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Event-driven screen-off restoration controller (zero polling, no wake locks).
 * Cancels countdown automatically if screen turns back on when configured.
 */
class ScreenStateMonitor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onRestoreTriggered: suspend () -> Unit
) {
    private val _remainingSeconds = MutableStateFlow<Int?>(null)
    val remainingSeconds: StateFlow<Int?> = _remainingSeconds.asStateFlow()

    private val _statusText = MutableStateFlow("Idle")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private var countdownJob: Job? = null
    private var registered = false

    @Volatile
    var isEnabled: Boolean = true
    @Volatile
    var delaySeconds: Int = 10
    @Volatile
    var cancelOnScreenOn: Boolean = true
    @Volatile
    var isGamingActive: Boolean = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (isEnabled && isGamingActive) {
                        startCountdown(delaySeconds.coerceIn(3, 300))
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (cancelOnScreenOn && countdownJob?.isActive == true) {
                        cancelCountdown("Cancelled — screen turned back on")
                    }
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
        cancelCountdown("Stopped")
    }

    fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = scope.launch {
            _statusText.value = "Restoring in ${seconds}s…"
            for (s in seconds downTo 1) {
                _remainingSeconds.value = s
                delay(1000L)
            }
            _remainingSeconds.value = null
            _statusText.value = "Screen-off restore triggered"
            onRestoreTriggered()
        }
    }

    fun cancelCountdown(reason: String = "Cancelled") {
        countdownJob?.cancel()
        countdownJob = null
        _remainingSeconds.value = null
        _statusText.value = reason
    }
}
