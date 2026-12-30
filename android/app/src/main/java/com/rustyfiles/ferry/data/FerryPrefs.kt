package com.rustyfiles.ferry.data

import android.content.Context
import android.os.Build

class FerryPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var deviceName: String
        get() = prefs.getString(KEY_DEVICE_NAME, null)?.takeIf { it.isNotBlank() } ?: defaultDeviceName()
        set(value) {
            prefs.edit().putString(KEY_DEVICE_NAME, value.trim()).apply()
        }

    var autoAcceptTrusted: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ACCEPT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_ACCEPT, value).apply()
        }

    var lastManualAddress: String
        get() = prefs.getString(KEY_LAST_ADDRESS, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_ADDRESS, value.trim()).apply()
        }

    fun getPeerAddress(peerId: String): String? =
        prefs.getString("$KEY_PEER_ADDR_PREFIX$peerId", null)?.takeIf { it.isNotBlank() }

    fun setPeerAddress(peerId: String, address: String) {
        val clean = address.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove("$KEY_PEER_ADDR_PREFIX$peerId").apply()
        } else {
            prefs.edit().putString("$KEY_PEER_ADDR_PREFIX$peerId", clean).apply()
        }
    }

    fun getPeerAlias(peerId: String): String? =
        prefs.getString("$KEY_PEER_ALIAS_PREFIX$peerId", null)?.takeIf { it.isNotBlank() }

    fun setPeerAlias(peerId: String, alias: String) {
        val clean = alias.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove("$KEY_PEER_ALIAS_PREFIX$peerId").apply()
        } else {
            prefs.edit().putString("$KEY_PEER_ALIAS_PREFIX$peerId", clean).apply()
        }
    }

    fun removePeerMeta(peerId: String) {
        prefs.edit()
            .remove("$KEY_PEER_ADDR_PREFIX$peerId")
            .remove("$KEY_PEER_ALIAS_PREFIX$peerId")
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "ferry_prefs"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_AUTO_ACCEPT = "auto_accept_trusted"
        private const val KEY_LAST_ADDRESS = "last_manual_address"
        private const val KEY_PEER_ADDR_PREFIX = "peer_addr_"
        private const val KEY_PEER_ALIAS_PREFIX = "peer_alias_"

        fun defaultDeviceName(): String {
            val model = Build.MODEL?.trim().orEmpty()
            return if (model.isNotEmpty()) model else "Android"
        }
    }
}
