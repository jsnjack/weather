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
// Locks the settings plugins to settings-gradle.lockfile; `make lock` writes it.
buildscript {
    configurations.classpath {
        resolutionStrategy.activateDependencyLocking()
    }
}
// Resolves download URLs for gradle/gradle-daemon-jvm.properties, so Gradle
// fetches the build JDK itself when no matching one is installed.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "weather-widget"
include(":app")
