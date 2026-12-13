plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// CI passes the build number, so every published build has a higher versionCode
// than the one before it. That is what the in-app updater compares.
val buildNumber = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull() ?: 1

// Release signing key, provided by CI from repository secrets. Every release must be
// signed with the same key, otherwise Android refuses to install it as an update.
val keystorePath = providers.environmentVariable("SHAREVO_KEYSTORE").orNull
val keystorePassword = providers.environmentVariable("SHAREVO_KEYSTORE_PASSWORD").orNull

android {
    namespace = "com.sharevo.app"
    // Recent Compose libraries need Android 17 (API 37.1+) to compile against.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.sharevo.app"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"

        // GitHub repository whose Releases the app checks for updates.
        buildConfigField("String", "UPDATE_REPO", "\"someonemo2003-pixel/Sharevo\"")
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null && keystorePassword != null) {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = "sharevo"
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        release {
            // Shrinking keeps the release APK small (the icon library is large).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Without the CI key (local builds), fall back to the debug key so the build still works.
            signingConfig = if (keystorePath != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.zxing.core)
    implementation(libs.code.scanner)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
