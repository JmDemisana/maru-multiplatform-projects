import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseNumber = runCatching {
    rootProject.file("NANAMI_REVIEW_RELEASE").readText().trim().toIntOrNull()
}.getOrNull() ?: 1

val appVersionName = providers.environmentVariable("NANAMI_REVIEW_DESKTOP_VERSION")
    .orElse(releaseNumber.toString())
    .get()

val appVersionCode = providers.environmentVariable("NANAMI_REVIEW_DESKTOP_VERSION_CODE")
    .orElse((releaseNumber * 1000).toString())
    .get()
    .toLongOrNull() ?: (releaseNumber * 1000L)

val desktopPackageVersion = appVersionName
    .substringBefore('-')
    .split('.')
    .take(3)
    .let { parts ->
        val major = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, 255) ?: releaseNumber.coerceIn(1, 255)
        val minor = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        "$major.$minor.$patch"
    }

// True 1:1 Single Source of Truth: compile the exact shared core & Compose UI from Android.
val sharedReviewCoreDir = layout.buildDirectory.dir("generated/sharedNanamiReviewCore")
val syncSharedNanamiReviewCore by tasks.registering(Sync::class) {
    from(rootProject.layout.projectDirectory.dir("apps/nanami-review/src/main/java")) {
        include(
            "io/maru/nanamireview/NanamiReviewVersion.kt",
            "io/maru/nanamireview/NanamiReviewModels.kt",
            "io/maru/nanamireview/AdaptiveEngine.kt",
            "io/maru/nanamireview/BuiltInContent.kt",
            "io/maru/nanamireview/LocalStudyParser.kt",
            "io/maru/nanamireview/NanamiAiIngestionClient.kt",
            "io/maru/nanamireview/NanamiReviewPlatform.kt",
            "io/maru/nanamireview/NanamiReviewRepository.kt",
            "io/maru/nanamireview/NanamiReviewTheme.kt",
            "io/maru/nanamireview/TextbookMath.kt",
            "io/maru/nanamireview/LessonSessionScreen.kt",
            "io/maru/nanamireview/PathAndPracticeScreens.kt",
            "io/maru/nanamireview/LibraryAndSettingsScreens.kt",
            "io/maru/nanamireview/NanamiReviewApp.kt"
        )
    }
    into(sharedReviewCoreDir)
}

val generatedBuildInfoDir = layout.buildDirectory.dir("generated/nanamiReviewDesktopBuildInfo")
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
        val pkgDir = outputDir.get().asFile.resolve("io/maru/nanamireview/desktop")
        pkgDir.mkdirs()
        pkgDir.resolve("NanamiReviewDesktopBuildInfo.kt").writeText(
            """
            package io.maru.nanamireview.desktop

            internal object NanamiReviewDesktopBuildInfo {
                const val VERSION_NAME: String = "$versionStr"
                const val VERSION_CODE: Long = ${codeVal}L
                const val CHANNEL: String = "$channelStr"
            }
            """.trimIndent() + "\n"
        )
    }
}

kotlin {
    jvmToolchain(21)
    sourceSets {
        named("main") {
            kotlin.srcDir(sharedReviewCoreDir)
            kotlin.srcDir(generatedBuildInfoDir)
        }
    }
}

tasks.named("compileKotlin") {
    dependsOn(syncSharedNanamiReviewCore, generateBuildInfo)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.json:json:20240303")
    // Pure Java PDF text extraction + scanned PDF page rasterization for AI ingestion
    implementation("org.apache.pdfbox:pdfbox:2.0.32")

    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "io.maru.nanamireview.desktop.MainKt"
        jvmArgs += listOf(
            "-Xmx640m",
            "-Dsun.java2d.dpiaware=true"
        )

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Nanami Review"
            packageVersion = desktopPackageVersion
            vendor = "Maru"
            description = "Nanami Review — Adaptive Daily Reviewer (Kotlin Multiplatform)"

            includeAllModules = false
            modules(
                "java.desktop",
                "java.logging",
                "java.management",
                "java.naming",
                "java.net.http",
                "java.xml",
                "jdk.crypto.ec",
                "jdk.unsupported"
            )

            windows {
                menu = true
                menuGroup = "Nanami Review"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "c94e8b21-3f1d-4d62-92a7-51f4c8209d4e"
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }
        }
    }
}
