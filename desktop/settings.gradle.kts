pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

// A separate Gradle build from the Android app: run it with `./gradlew -p desktop ...`.
rootProject.name = "sharevo-desktop"
