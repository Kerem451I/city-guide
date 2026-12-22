plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.cityguide.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.cityguide.app"
        minSdk = 26 // Android 8.0
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        // Address of the back-end, see gradle.properties.
        buildConfigField("String", "SERVER_URL", "\"${providers.gradleProperty("serverUrl").get()}\"")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    // Screens: Jetpack Compose with Material 3
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    // Phone database for the offline favourites
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    // Requests to the server
    implementation(libs.retrofit)
    implementation(libs.retrofit.json)
    implementation(libs.kotlinx.serialization.json)
    // Loading photos from the server
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    // OpenStreetMap
    implementation(libs.osmdroid)
}
