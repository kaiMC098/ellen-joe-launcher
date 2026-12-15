pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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
    }
}
rootProject.name = "ellen-joe-launcher"
include(":app")
// Ellen Phase 1 (Zalith wiring): real InputMap module copied from
// zalith-engine/InputMap/ to ./InputMap (see docs/ZALITH_INTEGRATION.md).
include(":InputMap")
project(":InputMap").projectDir = file("InputMap")
