import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

/**
 * The upload key for Google Play. Locally it is read from keystore.properties in the project
 * root (git-ignored, see keystore.properties.example); in CI from environment variables that the
 * release workflow fills from GitHub Secrets. The key and its passwords are never committed.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun releaseSigningValue(property: String, environmentVariable: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(environmentVariable)

val releaseStoreFile = releaseSigningValue("storeFile", "ALIAS_KEYSTORE_FILE")
val releaseStorePassword = releaseSigningValue("storePassword", "ALIAS_KEYSTORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("keyAlias", "ALIAS_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("keyPassword", "ALIAS_KEY_PASSWORD")
val hasReleaseKey = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { !it.isNullOrBlank() }

// The release workflow sets this so that a missing key fails the build instead of producing a
// debug-signed APK.
if (System.getenv("ALIAS_REQUIRE_RELEASE_SIGNING") == "true" && !hasReleaseKey) {
    throw GradleException(
        "Release signing is required, but the keystore is incomplete. Set ALIAS_KEYSTORE_FILE, " +
            "ALIAS_KEYSTORE_PASSWORD, ALIAS_KEY_ALIAS and ALIAS_KEY_PASSWORD."
    )
}

android {
    namespace = "com.aliasgame.app"
    // The APIs the code compiles against; current AndroidX libraries need 37.1. The runtime
    // behavior is chosen by targetSdk below.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.aliasgame.app"
        minSdk = 24
        // Google Play requires API 36 for new apps and updates since August 31, 2026.
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // With the orchestrator below, every UI test starts in a fresh process with cleared app
        // data, so settings such as the app language cannot leak from one test into the next.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Without the upload key (a contributor's machine, the pull request checks) the
            // release build is signed with the debug key, so it can still be built, installed
            // and tested. Such an APK cannot be uploaded to Google Play.
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                logger.info("No release key configured: the release build is signed with the debug key.")
                signingConfigs.getByName("debug")
            }
            // R8 shrinks and optimizes the code; resource shrinking then drops the resources
            // that no remaining code refers to.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Core AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.core.splashscreen)
    
    // Compose System
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.animation.core)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation & Data
    implementation(libs.navigation.compose)
    implementation(libs.datastore.preferences)

    // Hilt
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.hilt.compiler)

    // Serialization
    implementation(libs.kotlinx.serialization.json)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// AGP 9 compiles Kotlin itself ("built-in Kotlin"); this block replaces android.kotlinOptions.
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}
