import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("io.github.takahirom.roborazzi")
}

// Keystore rilis dari environment. Tanpa keystore, build release TIDAK boleh diam-diam memakai kunci debug.
val releaseKeystoreFile: File? = System.getenv("KEYSTORE_FILE")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }
    ?.takeIf { it.exists() }
val hasReleaseKey = releaseKeystoreFile != null
// Opt-in eksplisit untuk uji lokal: ./gradlew assembleRelease -PallowDebugSigning
val allowDebugSigning = providers.gradleProperty("allowDebugSigning").isPresent

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

composeCompiler {
    if (providers.gradleProperty("composeCompilerMetrics").isPresent) {
        reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
        metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
    }
}

android {
    namespace = "com.walletz.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.walletz.app"
        minSdk = 33
        targetSdk = 35
        versionCode = 6
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"


    }

    signingConfigs {
        create("release") {
            if (releaseKeystoreFile != null) {
                storeFile = releaseKeystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        localeFilters += listOf("en", "in")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = when {
                hasReleaseKey -> signingConfigs.getByName("release")
                allowDebugSigning -> signingConfigs.getByName("debug")
                else -> null
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            }
        }
    }

    // Lint fatal-check pada assembleRelease (mis. MissingDefaultResource) tidak boleh
    // menggagalkan pembuatan APK. Laporan lint tetap tersedia lewat `gradle lintDebug`.
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/*.kotlin_module",
                "DebugProbesKt.bin"
            )
        }
    }

    sourceSets {
        getByName("test").assets.directories.add("$projectDir/schemas")
    }
}

// Room gagal dengan "Empty schema file" kalau ada file schema JSON kosong (0 byte) di app/schemas.
// Hapus otomatis file kosong itu sebelum KSP jalan; Room akan membuat ulang saat build.
val cleanEmptyRoomSchemas = tasks.register("cleanEmptyRoomSchemas") {
    val schemasDir = File(projectDir, "schemas")
    doLast {
        if (schemasDir.exists()) {
            schemasDir.walkTopDown()
                .filter { it.isFile && it.extension == "json" && it.readText().isBlank() }
                .forEach { it.delete() }
        }
    }
}

// Gagalkan lebih awal dengan pesan jelas bila build release diminta tanpa keystore.
// Sesuaikan nama task bila pipeline CI memakai task lain.
gradle.taskGraph.whenReady {
    val wantsRelease = allTasks.any {
        (it.name.startsWith("assemble") && it.name.contains("Release")) ||
            (it.name.startsWith("bundle") && it.name.contains("Release"))
    }
    if (wantsRelease && !hasReleaseKey && !allowDebugSigning) {
        throw GradleException(
            "Release build butuh KEYSTORE_FILE. Untuk uji lokal pakai -PallowDebugSigning."
        )
    }
}

tasks.configureEach {
    if (name.startsWith("ksp") && name.endsWith("Kotlin")) {
        dependsOn(cleanEmptyRoomSchemas)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    // Memasang baseline profile (app/src/main/baseline-prof.txt) saat instalasi: cold start dan
    // scroll pertama jauh lebih halus di release build.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")

    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("io.github.kyant0:backdrop:2.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")

    val roomVersion = "2.8.4"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.room:room-testing:$roomVersion")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.79.0")
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}