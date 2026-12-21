plugins {
    // Kotlin matches the Sparky IPTV build. AGP is newer (8.7) for Android 15 (API 35); it runs on
    // the repo's Gradle 8.9 wrapper.
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20"
    // Room's code generator.
    id("com.google.devtools.ksp") version "2.0.20-1.0.25"
}

// Every GitHub build gets a higher version so updates install over the old app.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val appVersion = "0.7"

android {
    namespace = "com.ashwin.sparkyphotoframe"
    compileSdk = 35

    defaultConfig {
        // Registered in the Google Cloud "Android" OAuth client together with the release key's SHA-1.
        applicationId = "com.ashwin.sparkyphotoframe"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "$appVersion (build $buildNumber)"

        // The "Web application" OAuth client used for sign-in on the phone (docs/auth-decision.md).
        // Comes from GitHub secrets, never from source.
        buildConfigField("String", "WEB_CLIENT_ID", quoted(System.getenv("PF_OAUTH_CLIENT_ID_WEB")))
        buildConfigField("String", "WEB_CLIENT_SECRET", quoted(System.getenv("PF_OAUTH_CLIENT_SECRET_WEB")))
    }

    // The signing key lives in GitHub Actions secrets (never in the repo). It must never change,
    // because Google's Android OAuth client is tied to its SHA-1.
    val keystorePath = System.getenv("PF_KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storeType = "pkcs12"
                storePassword = System.getenv("PF_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PF_KEY_ALIAS")
                // The keystore is PKCS12, where the key password is the store password.
                keyPassword = System.getenv("PF_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("PF_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 removes unused library code. Names are kept (proguard-rules.pro) so logs stay readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=androidx.tv.material3.ExperimentalTvMaterial3Api")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

fun quoted(s: String?) = "\"" + (s ?: "").replace("\\", "\\\\").replace("\"", "\\\"") + "\""

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    // Already in the app through activity-compose; named so the screensaver can use it directly.
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Saved sets (Room) and settings (DataStore), both pre-approved in the brief.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Downloads that carry on after a restart (WorkManager, pre-approved for M2 in the plan).
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
}
