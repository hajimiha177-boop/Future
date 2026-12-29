package com.future.vpn.data

import android.content.Context
import com.future.vpn.core.ClashMode

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("future_prefs", Context.MODE_PRIVATE)

    var mode: ClashMode
        get() = ClashMode.fromWire(prefs.getString(KEY_MODE, ClashMode.RULE.wire))
        set(value) {
            prefs.edit().putString(KEY_MODE, value.wire).apply()
        }

    var activeProfileId: String
        get() = prefs.getString(KEY_PROFILE, ProfileRepository.BUILTIN_ID) ?: ProfileRepository.BUILTIN_ID
        set(value) {
            prefs.edit().putString(KEY_PROFILE, value).apply()
        }

    var apiSecret: String
        get() {
            val existing = prefs.getString(KEY_SECRET, null)
            if (!existing.isNullOrBlank()) return existing
            val generated = com.future.vpn.core.ClashConfigFactory.generateSecret()
            prefs.edit().putString(KEY_SECRET, generated).apply()
            return generated
        }
        set(value) {
            prefs.edit().putString(KEY_SECRET, value).apply()
        }

    var selectedNode: String?
        get() = prefs.getString(KEY_NODE, null)
        set(value) {
            prefs.edit().putString(KEY_NODE, value).apply()
        }

    companion object {
        private const val KEY_MODE = "mode"
        private const val KEY_PROFILE = "profile"
        private const val KEY_SECRET = "secret"
        private const val KEY_NODE = "node"
    }
}
