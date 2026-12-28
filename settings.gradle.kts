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
    }
}

rootProject.name = "NorthbeamStudio"
include(":app")
include(":core:model")
include(":core:datastore")
include(":core:chat")
include(":feature:camera2")
include(":feature:compositor")
include(":feature:encode")
include(":feature:rtmp")
include(":feature:engine")
