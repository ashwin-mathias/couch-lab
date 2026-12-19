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
    }
}

rootProject.name = "SparkyIPTV"
// 3.0: shared code in core/, each app under apps/ (see docs/ARCHITECTURE.md §2).
include(":core")
include(":apps:android-tv")
include(":apps:desktop")

// 3.2: the FFmpeg audio decoder, only when CI fetched its sources (tools/ffmpeg/build.sh).
if (file("third_party/media/libraries/decoder_ffmpeg/src/main/jni/CMakeLists.txt").exists()) {
    include(":ffmpeg-decoder")
    project(":ffmpeg-decoder").projectDir = file("apps/ffmpeg-decoder")
}
