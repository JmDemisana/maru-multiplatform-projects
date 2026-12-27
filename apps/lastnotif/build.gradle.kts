import java.util.Properties

plugins {
    id("maru.android.application")
    id("maru.android.compose")
}

val maruAudioReleaseNumber = runCatching {
    rootProject.file("MARU_AUDIO_RELEASE").readText().trim().toIntOrNull()
}.getOrNull() ?: 3

val resolvedVersionName = providers.environmentVariable("MARU_AUDIO_VERSION_NAME")
    .getOrElse(maruAudioReleaseNumber.toString())

val resolvedVersionCode = providers.environmentVariable("MARU_AUDIO_VERSION_CODE")
    .orNull
    ?.toIntOrNull()
    ?: (maruAudioReleaseNumber * 1000)

android {
    namespace = "io.maru.lastnotif"

    defaultConfig {
        applicationId = "io.maru.lastnotif"
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName
    }

    buildFeatures.buildConfig = true

    val keystorePropsFile = rootProject.file("apps/lastnotif/keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) load(keystorePropsFile.inputStream())
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                val storeFilePath = keystoreProps.getProperty("storeFile") ?: "keystore/release.keystore"
                storeFile = rootProject.file("apps/lastnotif/$storeFilePath")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.bundles.compose.core)
    implementation(libs.compose.icons.extended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime)
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.coil.compose)

    // Network & serialization
    implementation(libs.bundles.network)

    // DataStore
    implementation(libs.androidx.datastore.prefs)

    // Media
    implementation(libs.androidx.media)

    implementation(project(":libs:shared-utils"))
    implementation(project(":libs:shared-ui"))

    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
