// Sparky Photo Frame (M0 spike): a standalone Gradle build, so the Sparky IPTV build is untouched.
// Build from the repo root with:  ./gradlew -p photo-frame assembleRelease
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

rootProject.name = "SparkyPhotoFrame"
