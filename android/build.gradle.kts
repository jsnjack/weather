buildscript {
    // Locks the build plugins to buildscript-gradle.lockfile; `make lock` writes it.
    configurations.classpath {
        resolutionStrategy.activateDependencyLocking()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.4.1" apply false
    kotlin("plugin.serialization") version "2.4.21" apply false
}
