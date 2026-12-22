// The project has two modules:
//   :app    -> the Android application
//   :server -> the back-end (Ktor + SQLite) that runs on the laptop
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "city-guide"
include(":app", ":server")
