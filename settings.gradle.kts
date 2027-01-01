pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "AriaBoost"
include(":app")
include(":common:utils")
include(":common:ui")
include(":component:engine")
include(":component:settings")
include(":component:downloads")
include(":component:system")
include(":component:scheduler")
include(":component:extractors")
include(":component:browser")
include(":component:adblock")
include(":component:userscript")
include(":component:sdk")
include(":integration:download-engine")
include(":feature:onboarding")
include(":feature:settings")
include(":feature:details")
include(":feature:downloads")
include(":feature:scheduler")
include(":feature:grabber")
include(":feature:browser")
include(":feature:reader")
include(":feature:textviewer")
