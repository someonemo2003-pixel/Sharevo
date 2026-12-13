import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

// Same numbering as the Android app: 0.1.<CI run number>.
val buildNumber = System.getenv("VERSION_CODE") ?: "0"
val appVersion = "0.1.$buildNumber"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jmdns:jmdns:3.6.5")
    implementation("com.google.zxing:core:3.5.4")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

compose.desktop {
    application {
        mainClass = "com.sharevo.desktop.MainKt"
        jvmArgs += listOf("-Dsharevo.version=$appVersion")

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Sharevo"
            packageVersion = appVersion
            description = "Send and receive files with Sharevo phones over Wi-Fi"
            vendor = "Fatma Ashraf"
            includeAllModules = true
            windows {
                iconFile.set(project.file("icon.ico"))
                menu = true
                shortcut = true
                perUserInstall = true
                dirChooser = true
                menuGroup = "Sharevo"
                // Fixed so a newer installer upgrades the old one instead of installing twice.
                upgradeUuid = "6f2b8c1e-4d7a-4b0e-9a51-3c9e2f7d8a14"
            }
        }
    }
}
