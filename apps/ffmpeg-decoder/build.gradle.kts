// The FFmpeg audio decoder (3.2): media3's decoder_ffmpeg extension at the player's version, built
// from source in CI (tools/ffmpeg/build.sh fetches it into third_party/). Included in the build only
// when that folder exists (settings.gradle.kts), so a local build without it still works; the app
// then plays as in 3.1.2, without software DTS.
plugins {
    id("com.android.library")
}

val extDir = rootProject.file("third_party/media/libraries/decoder_ffmpeg/src/main")

android {
    namespace = "androidx.media3.decoder.ffmpeg"
    compileSdk = 34
    System.getenv("ANDROID_NDK_VERSION")?.takeIf { it.isNotBlank() }?.let { ndkVersion = it }

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_static" } }
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    sourceSets {
        getByName("main") {
            java.srcDir(File(extDir, "java"))
        }
    }
    externalNativeBuild {
        cmake { path = File(extDir, "jni/CMakeLists.txt") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

dependencies {
    implementation("androidx.media3:media3-decoder:1.4.1")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.annotation:annotation:1.8.2")
    compileOnly("org.checkerframework:checker-qual:3.13.0")
    compileOnly("org.jetbrains.kotlin:kotlin-annotations-jvm:1.9.0")
}
