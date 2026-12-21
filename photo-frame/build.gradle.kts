plugins {
    // Same plugin versions as the Sparky IPTV build.
    id("com.android.application") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "2.0.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20"
}

// Every GitHub build gets a higher version so updates install over the old app.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val appVersion = "0.1-spike"

android {
    namespace = "com.ashwin.sparkyphotoframe"
    compileSdk = 34

    defaultConfig {
        // Registered in the Google Cloud "Android" OAuth client together with the release key's SHA-1.
        applicationId = "com.ashwin.sparkyphotoframe"
        minSdk = 26
        targetSdk = 34
        versionCode = buildNumber
        versionName = "$appVersion (build $buildNumber)"

        // OAuth client for the device-flow test (Option B). Comes from GitHub secrets, never from source.
        // Option A needs no client ID in code: Google matches the package name and signing key.
        buildConfigField("String", "TV_CLIENT_ID", quoted(System.getenv("PF_OAUTH_CLIENT_ID_TV")))
        buildConfigField("String", "TV_CLIENT_SECRET", quoted(System.getenv("PF_OAUTH_CLIENT_SECRET_TV")))
        // Option A2 test: a "Web application" client, passed to Play services as the server client.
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
            // The spike keeps R8 off so nothing breaks in the auth library; M1 turns it on.
            isMinifyEnabled = false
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
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Option A: Google Identity Services AuthorizationClient (Play services holds the credential).
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
}
