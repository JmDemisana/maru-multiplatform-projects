import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

val maruAudioReleaseNumber = runCatching {
    rootProject.file("MARU_AUDIO_RELEASE").readText().trim().toIntOrNull()
}.getOrNull() ?: 3

val appVersionName = providers.environmentVariable("MARU_AUDIO_DESKTOP_VERSION")
    .orElse(maruAudioReleaseNumber.toString())
    .get()

val appVersionCode = providers.environmentVariable("MARU_AUDIO_DESKTOP_VERSION_CODE")
    .orElse((maruAudioReleaseNumber * 1000).toString())
    .get()
    .toLongOrNull() ?: (maruAudioReleaseNumber * 1000L)

val desktopPackageVersion = appVersionName
    .substringBefore('-')
    .split('.')
    .take(3)
    .let { parts ->
        val major = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, 255) ?: maruAudioReleaseNumber.coerceIn(1, 255)
        val minor = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        "$major.$minor.$patch"
    }

// True 1:1 Single Source of Truth: compile the exact shared core & Compose UI screens from Android.
val sharedAudioCoreDir = layout.buildDirectory.dir("generated/sharedMaruAudioCore")
val syncSharedMaruAudioCore by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.dir("apps/lastnotif/src/main/java")) {
        include(
            "io/maru/lastnotif/MaruAudioVersion.kt",
            "io/maru/lastnotif/MaruAudioDiskCache.kt",
            "io/maru/lastnotif/MaruAudioPlatform.kt",
            "io/maru/lastnotif/MaruAudioTheme.kt",
            "io/maru/lastnotif/LastFmScrobbler.kt",
            "io/maru/lastnotif/LastNotifApiClient.kt",
            "io/maru/lastnotif/ItunesClient.kt",
            "io/maru/lastnotif/LastFmRecommendationsEngine.kt",
            "io/maru/lastnotif/MaruAudioUiComponents.kt",
            "io/maru/lastnotif/DiscoveryAndSearchScreens.kt",
            "io/maru/lastnotif/ProfileScreen.kt",
            "io/maru/lastnotif/NamiRecScreen.kt",
            "io/maru/lastnotif/ControlAndSettingsScreens.kt",
            "io/maru/lastnotif/MaruAudioApp.kt"
        )
    }
    into(sharedAudioCoreDir)
}

val generatedBuildInfoDir = layout.buildDirectory.dir("generated/maruAudioDesktopBuildInfo")
val generateBuildInfo by tasks.registering {
    val outputDir = generatedBuildInfoDir
    val versionStr = appVersionName
    val codeVal = appVersionCode
    val channelStr = if (versionStr.contains("rotator", ignoreCase = true)) "rotator" else "stable"
    inputs.property("version", versionStr)
    inputs.property("code", codeVal)
    inputs.property("channel", channelStr)
    outputs.dir(outputDir)
    doLast {
        val pkgDir = outputDir.get().asFile.resolve("io/maru/lastnotif/desktop")
        pkgDir.mkdirs()
        pkgDir.resolve("MaruAudioDesktopBuildInfo.kt").writeText(
            """
            package io.maru.lastnotif.desktop

            internal object MaruAudioDesktopBuildInfo {
                const val VERSION_NAME: String = "$versionStr"
                const val VERSION_CODE: Long = ${codeVal}L
                const val CHANNEL: String = "$channelStr"
                const val REPO_SLUG: String = "JmDemisana/maru-multiplatform-projects"
            }
            """.trimIndent() + "\n"
        )
    }
}

kotlin {
    jvmToolchain(21)
    sourceSets {
        named("main") {
            kotlin.srcDir(sharedAudioCoreDir)
            kotlin.srcDir(generatedBuildInfoDir)
        }
    }
}

tasks.named("compileKotlin") {
    dependsOn(syncSharedMaruAudioCore, generateBuildInfo)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")

    implementation("io.coil-kt.coil3:coil-compose:3.3.0") {
        exclude(group = "androidx.compose.runtime")
        exclude(group = "androidx.compose.foundation")
        exclude(group = "androidx.compose.ui")
        exclude(group = "androidx.lifecycle")
        exclude(group = "androidx.savedstate")
    }
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0") {
        exclude(group = "androidx.compose.runtime")
        exclude(group = "androidx.lifecycle")
    }

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.json:json:20240303")

    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "io.maru.lastnotif.desktop.MainKt"
        jvmArgs += listOf(
            "-Xmx512m",
            "-Dsun.java2d.dpiaware=true"
        )

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Maru Audio"
            packageVersion = desktopPackageVersion
            vendor = "Maru"
            description = "Maru Audio Desktop (Kotlin Multiplatform)"
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))

            includeAllModules = false
            modules(
                "java.desktop",
                "java.logging",
                "java.naming",
                "java.net.http",
                "jdk.crypto.ec",
                "jdk.httpserver",
                "jdk.unsupported"
            )

            windows {
                menu = true
                menuGroup = "Maru Audio"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "a61f3d08-7f4e-4b32-9b1c-84d2c7e51a03"
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }
        }
    }
}
