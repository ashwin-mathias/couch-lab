plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Every GitHub build gets a higher version so updates install over the old app.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
// Bump this with each release and add a matching entry to app/src/main/assets/changelog.json.
val appVersion = "3.2"

android {
    namespace = "com.sparky.iptv"
    compileSdk = 34
    // 3.2: the NDK that strips the FFmpeg decoder's native library (set by CI; AGP's default NDK isn't on the runner).
    System.getenv("ANDROID_NDK_VERSION")?.takeIf { it.isNotBlank() }?.let { ndkVersion = it }

    defaultConfig {
        applicationId = "com.sparky.iptv"
        minSdk = 23
        targetSdk = 34
        versionCode = buildNumber
        versionName = "$appVersion (build $buildNumber)"
    }

    // The signing key lives in GitHub Actions secrets (never in the repo). Without them the build is unsigned.
    val keystorePath = System.getenv("KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs {
            create("sparky") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // 2.8: R8 removes unused library code (the APK went from 11 MB to about 4 MB). Names are
            // kept (-dontobfuscate in proguard-rules.pro) so crash reports in Diagnostics stay readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("sparky")?.let { signingConfig = it }
        }
        debug {
            signingConfigs.findByName("sparky")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.tv.material3.ExperimentalTvMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
        )
    }
    // 3.1: the screens are shared with the desktop app (ui-tv/); compiled here with Android's Compose.
    sourceSets {
        getByName("main") {
            java.srcDir("../../ui-tv/src/main/kotlin")
        }
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Coroutines debugger data and Kotlin build metadata aren't used at run time (2.8).
            excludes += "DebugProbesKt.bin"
            excludes += "kotlin-tooling-metadata.json"
        }
    }
}

dependencies {
    // 3.0: the shared code (no Android in it).
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.tv:tv-material:1.0.0")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")

    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.4.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // 3.2: software audio decoding (FFmpeg, LGPL), when CI built it. DefaultRenderersFactory finds it by reflection.
    if (rootProject.findProject(":ffmpeg-decoder") != null) implementation(project(":ffmpeg-decoder"))
}
