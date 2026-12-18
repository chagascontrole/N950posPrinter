package com.example.mpn950printer.storage

import android.content.Context

data class ConnectionConfig(
    val accessToken: String = "",
    val terminalId: String = "",
    val externalReferencePrefix: String = "n950-img"
)

data class HomeShortcutsConfig(
    val bluetooth: Boolean = true,
    val settings: Boolean = true,
    val fileManager: Boolean = true,
    val camera: Boolean = true,
    val print: Boolean = true,
    val home: Boolean = true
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

    fun loadShortcuts(): HomeShortcutsConfig = HomeShortcutsConfig(
        bluetooth = prefs.getBoolean("home_bluetooth", true),
        settings = prefs.getBoolean("home_settings", true),
        fileManager = prefs.getBoolean("home_file_manager", true),
        camera = prefs.getBoolean("home_camera", true),
        print = prefs.getBoolean("home_print", true),
        home = prefs.getBoolean("home_home", true)
    )

    fun saveShortcuts(config: HomeShortcutsConfig) {
        prefs.edit()
            .putBoolean("home_bluetooth", config.bluetooth)
            .putBoolean("home_settings", config.settings)
            .putBoolean("home_file_manager", config.fileManager)
            .putBoolean("home_camera", config.camera)
            .putBoolean("home_print", config.print)
            .putBoolean("home_home", config.home)
            .apply()
    }
}
