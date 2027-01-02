import java.util.Properties

plugins {
    id("maru.android.application")
    id("maru.android.compose")
}

val releaseNumber = runCatching {
    rootProject.file("NANAMI_REVIEW_RELEASE").readText().trim().toIntOrNull()
}.getOrNull() ?: 1

val resolvedVersionName = providers.environmentVariable("NANAMI_REVIEW_VERSION_NAME")
    .getOrElse(releaseNumber.toString())

val resolvedVersionCode = providers.environmentVariable("NANAMI_REVIEW_VERSION_CODE")
    .orNull
    ?.toIntOrNull()
    ?: (releaseNumber * 1000)

android {
    namespace = "io.maru.nanamireview"

    defaultConfig {
        applicationId = "io.maru.nanamireview"
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName
    }

    buildFeatures.buildConfig = true

    val keystorePropsFile = rootProject.file("apps/nanami-review/keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystorePropsFile.exists()) load(keystorePropsFile.inputStream())
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                val storeFilePath = keystoreProps.getProperty("storeFile") ?: "keystore/nanami-review-release.jks"
                storeFile = rootProject.file("apps/nanami-review/$storeFilePath")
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
    implementation(libs.androidx.activity.compose)
    implementation(libs.bundles.network)
    implementation(libs.coroutines.android)

    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
