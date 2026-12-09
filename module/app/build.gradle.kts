import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.rushiranpise.spenmod"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.rushiranpise.spenmod"
        minSdk = 33
        targetSdk = 36
        versionCode = 14
        versionName = "1.0.13"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Same certificate as the debug build so local builds install as updates.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Supplied at runtime by LSPosed / Vector.
    compileOnly("de.robv.android.xposed:api:82")

    // Material 3 Expressive settings UI, matched to the existing camera module.
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.compose.ui:ui:1.11.0-beta02")
    implementation("androidx.compose.foundation:foundation:1.11.0-beta02")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
