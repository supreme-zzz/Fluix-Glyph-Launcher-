package com.fluix.launcher

import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity

class PinActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = Prefs(this)
        if (!prefs.shortcutPinningEnabled) {
            Toast.makeText(this, "Enable Shortcut Pinning in Fluix settings first", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = runCatching { launcherApps?.getPinItemRequest(intent) }.getOrNull()

        if (request != null &&
            request.isValid &&
            request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT
        ) {
            val shortcutInfo = request.shortcutInfo
            if (shortcutInfo != null && runCatching { request.accept() }.getOrDefault(false)) {
                prefs.addPinnedShortcut(
                    packageName = shortcutInfo.`package`,
                    shortcutId = shortcutInfo.id
                )
                val label = shortcutInfo.shortLabel?.toString()?.takeIf { it.isNotBlank() } ?: "Shortcut"
                Toast.makeText(this, "Pinned $label to Fluix", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
