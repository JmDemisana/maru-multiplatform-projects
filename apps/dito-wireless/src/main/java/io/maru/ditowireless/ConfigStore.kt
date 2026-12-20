package io.maru.ditowireless

import android.content.Context
import com.google.gson.Gson

data class DitoConfig(
    val routerUrl: String = "http://192.168.8.1",
    val username: String = "admin",
    val password: String = "",
    val rememberCredentials: Boolean = false,
    val deviceNames: Map<String, String> = emptyMap(),
)

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("dito_wireless_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): DitoConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return DitoConfig()
        return try {
            val parsed = gson.fromJson(raw, DitoConfig::class.java) ?: DitoConfig()
            DitoConfig(
                routerUrl = parsed.routerUrl.ifBlank { "http://192.168.8.1" },
                username = parsed.username.ifBlank { "admin" },
                password = if (parsed.rememberCredentials) parsed.password else "",
                rememberCredentials = parsed.rememberCredentials,
                deviceNames = parsed.deviceNames ?: emptyMap(),
            )
        } catch (_: Exception) {
            DitoConfig()
        }
    }

    fun save(config: DitoConfig) {
        val toWrite = if (config.rememberCredentials) config else config.copy(password = "")
        prefs.edit().putString(KEY_CONFIG, gson.toJson(toWrite)).apply()
    }

    private companion object {
        const val KEY_CONFIG = "config_json"
    }
}
