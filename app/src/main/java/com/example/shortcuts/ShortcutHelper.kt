package com.example.shortcuts

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R

object ShortcutHelper {
    const val ACTION_GAMING = "com.aistudio.sonicdpimanager.ACTION_GAMING_MODE"
    const val ACTION_NORMAL = "com.aistudio.sonicdpimanager.ACTION_NORMAL_MODE"
    const val ACTION_EMERGENCY = "com.aistudio.sonicdpimanager.ACTION_EMERGENCY_RESET"
    const val ACTION_PROFILE = "com.aistudio.sonicdpimanager.ACTION_APPLY_PROFILE"
    const val EXTRA_PROFILE_ID = "extra_profile_id"

    fun canPinShortcuts(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun pinActionShortcut(
        context: Context,
        id: String,
        shortLabel: String,
        action: String,
        profileId: Long? = null,
        isGamingIcon: Boolean = true
    ): Boolean {
        if (!canPinShortcuts(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (profileId != null) putExtra(EXTRA_PROFILE_ID, profileId)
        }
        val iconRes = if (isGamingIcon) R.drawable.ic_qs_gaming else R.drawable.ic_qs_normal
        val info = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel.take(18))
            .setLongLabel(shortLabel.take(32))
            .setIcon(IconCompat.createWithResource(context, iconRes))
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }
}
