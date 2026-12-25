plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** The build for Google Play: signed by store/sign.ps1, and without medicines and the coach's side. */
val forStore = providers.gradleProperty("store").isPresent

android {
    namespace = "io.github.khaledx5.kalteh"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "io.github.khaledx5.kalteh"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 17
        versionName = "1.15.0"
        buildConfigField("boolean", "FULL", "${!forStore}")
    }
    buildTypes {
        release {
            // This PC's debug key signs what is installed by hand, so updates install over it.
            // With -Pstore nothing signs it here: store/sign.ps1 does, and asks for the password.
            if (!forStore) signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin { jvmToolchain(libs.versions.jvmToolchain.get().toInt()) }

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.play.services.auth)
    testImplementation(libs.junit)
}
