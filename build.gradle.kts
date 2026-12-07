buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // Override built-in KGP 2.2.10 milik AGP 9.1.1 ke 2.4.20 agar cocok dengan metadata 2.4.0 dari backdrop:2.0.1.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}

plugins {
    id("com.android.application") version "9.1.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("com.google.devtools.ksp") version "2.3.6" apply false
    id("io.github.takahirom.roborazzi") version "1.79.0" apply false
}
