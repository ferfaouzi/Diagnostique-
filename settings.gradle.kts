val jvmOnly = providers.gradleProperty("jvmOnly").orNull == "true"

pluginManagement {
    repositories {
        if (providers.gradleProperty("jvmOnly").orNull != "true") google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (!jvmOnly) google()
        mavenCentral()
    }
}

rootProject.name = "AutoExpertDiagnostic"

// Pure Kotlin/JVM modules: build anywhere a JDK is available.
include(
    ":dtc-decoder",
    ":obd2-communication",
    ":diagnostic-engine",
    ":electrical-diagnostics",
    ":data-import-export",
    ":wiring-library",
    ":vehicle-simulator",
)

// Android modules need the Android SDK and Google's Maven repository.
// `-PjvmOnly=true` lets the core modules be built and tested without them.
if (!jvmOnly) {
    include(
        ":vehicle-database",
        ":diagnostic-reports",
        ":offline-ai",
        ":app",
    )
}
