package io.maru.launcher.core

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File

/**
 * Pure Kotlin JSON persistence for Nanami Launcher configuration & layout backups.
 */
object LauncherJsonStore {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun toJson(config: LauncherConfig): String = gson.toJson(config)

    fun fromJson(json: String): LauncherConfig? = runCatching {
        gson.fromJson(json, LauncherConfig::class.java)
    }.getOrNull()

    fun saveToFile(file: File, config: LauncherConfig) {
        file.parentFile?.mkdirs()
        file.writeText(toJson(config), Charsets.UTF_8)
    }

    fun loadFromFile(file: File): LauncherConfig? {
        if (!file.exists()) return null
        return fromJson(file.readText(Charsets.UTF_8))
    }
}
