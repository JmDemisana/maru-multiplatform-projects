package io.maru.ditowireless

import android.content.Context
import com.google.gson.Gson

data class KnownDevice(
    val displayName: String = "",
    val rawHostname: String = "",
    val model: String = "",
    val category: String = "device",
    val lastIp: String = "",
    val lastSsid: String = "",
    val lastSeen: Long = 0L,
)

data class DitoConfig(
    val routerUrl: String = "http://192.168.8.1",
    val username: String = "admin",
    val password: String = "",
    val rememberCredentials: Boolean = false,
    val deviceNames: Map<String, String> = emptyMap(),
    val knownDevices: Map<String, KnownDevice> = emptyMap(),
)

private fun normalizeMacKey(raw: String): String =
    raw.trim().replace('-', ':').uppercase()

private fun normalizeConfig(config: DitoConfig): DitoConfig {
    val normNames = buildMap {
        for ((k, v) in config.deviceNames.orEmpty()) {
            val key = normalizeMacKey(k)
            val value = v.trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                put(key, value)
            }
        }
    }
    val normKnown = buildMap {
        for ((k, v) in config.knownDevices.orEmpty()) {
            val key = normalizeMacKey(k)
            if (key.isNotEmpty()) {
                put(
                    key,
                    KnownDevice(
                        displayName = v.displayName.orEmpty(),
                        rawHostname = v.rawHostname.orEmpty(),
                        model = v.model.orEmpty(),
                        category = v.category.orEmpty().ifBlank { "device" },
                        lastIp = v.lastIp.orEmpty(),
                        lastSsid = v.lastSsid.orEmpty(),
                        lastSeen = v.lastSeen,
                    )
                )
            }
        }
    }
    return DitoConfig(
        routerUrl = normalizeRouterUrl(config.routerUrl),
        username = config.username.ifBlank { "admin" },
        password = if (config.rememberCredentials) config.password else "",
        rememberCredentials = config.rememberCredentials,
        deviceNames = normNames,
        knownDevices = normKnown,
    )
}

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("dito_wireless_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): DitoConfig {
        val raw = prefs.getString(KEY_CONFIG, null) ?: return DitoConfig()
        return try {
            val parsed = gson.fromJson(raw, DitoConfig::class.java) ?: DitoConfig()
            normalizeConfig(parsed)
        } catch (_: Exception) {
            DitoConfig()
        }
    }

    fun save(config: DitoConfig) {
        val toWrite = normalizeConfig(config)
        prefs.edit().putString(KEY_CONFIG, gson.toJson(toWrite)).apply()
    }

    private companion object {
        const val KEY_CONFIG = "config_json"
    }
}
