pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://api.xposed.info/")
    }
}

rootProject.name = "AutoLauncher"

include(
    ":app",
    ":core",
    ":launcher",
    ":map-host",
    ":media",
    ":shade",
    ":telemetry",
    ":updater",
    ":diagnostics",
)
