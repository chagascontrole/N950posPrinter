package com.example.mpn950printer.storage

import android.content.Context

data class ConnectionConfig(
    val accessToken: String = "",
    val terminalId: String = "",
    val externalReferencePrefix: String = "n950-img"
)

class ConfigStorage(context: Context) {
    private val prefs = context.getSharedPreferences("mp_n950_config", Context.MODE_PRIVATE)

    fun load(): ConnectionConfig = ConnectionConfig(
        accessToken = prefs.getString("access_token", "").orEmpty(),
        terminalId = prefs.getString("terminal_id", "").orEmpty(),
        externalReferencePrefix = prefs.getString("ext_ref", "n950-img").orEmpty()
    )

    fun saveField(key: String, value: String) {
        prefs.edit().putString(key, value.trim()).apply()
    }

    fun clearField(key: String) {
        prefs.edit().remove(key).apply()
    }
}
