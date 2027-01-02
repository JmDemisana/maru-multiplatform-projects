pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "maru-multiplatform-projects"

fun includeIfPresent(path: String) {
    val dir = path.removePrefix(":").replace(':', '/')
    if (file(dir).isDirectory) include(path)
}

// Native Android & Multiplatform apps
includeIfPresent(":apps:lastnotif")
includeIfPresent(":apps:maru-audio-desktop")
includeIfPresent(":apps:marucast")
includeIfPresent(":apps:marucast-gaming")
includeIfPresent(":apps:tup-ers")
includeIfPresent(":apps:nami-space")
includeIfPresent(":apps:manime")
includeIfPresent(":apps:manime-desktop")
includeIfPresent(":apps:nanami-movies")
includeIfPresent(":apps:nanami-movies-desktop")
includeIfPresent(":apps:marumusic")
includeIfPresent(":apps:maru-adbhost")
includeIfPresent(":apps:maru-study")
includeIfPresent(":apps:maru-cam")
includeIfPresent(":apps:dito-wireless")
includeIfPresent(":apps:nanami-launcher")
includeIfPresent(":apps:nanami-review")
includeIfPresent(":apps:nanami-review-desktop")


// Shared libraries
includeIfPresent(":libs:shared-ui")
includeIfPresent(":libs:shared-utils")
includeIfPresent(":libs:shared-network")
