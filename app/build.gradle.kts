import com.android.build.api.dsl.ApplicationExtension

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

configure<ApplicationExtension> {
    namespace = "com.sbjbiz.recordx"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    // Set by the release workflow; without them the build is unsigned.
    val keystorePath = System.getenv("RX_KEYSTORE")
    val signingReady = !keystorePath.isNullOrBlank() && file(keystorePath).exists()

    signingConfigs {
        if (signingReady) create("release") {
            storeFile = file(keystorePath!!)
            storePassword = System.getenv("RX_KEYSTORE_PASSWORD")
            keyAlias = "recordx"
            keyPassword = System.getenv("RX_KEYSTORE_PASSWORD")
        }
    }

    defaultConfig {
        applicationId = "com.sbjbiz.recordx"
        minSdk = 26
        // 36 on purpose: apps targeting 37 are cut off from Wireless debugging on
        // Android 17 unless they ask for local network access. See README.
        targetSdk = 36
        versionCode = providers.gradleProperty("rxVersionCode").get().toInt()
        versionName = providers.gradleProperty("rxVersionName").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingReady) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "org/bouncycastle/pqc/**"
        }
        jniLibs {
            // 64-bit ARM only.
            excludes += listOf("**/x86/**", "**/x86_64/**", "**/armeabi-v7a/**")
        }
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-service:2.11.0")
    implementation("androidx.activity:activity-compose:1.13.0")

    // Jetpack Compose
    implementation(platform("androidx.compose:compose-bom:2026.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.compose.material:material-icons-extended")

    // Lucide icons — modern, consistent icon set (1300+ icons)
    implementation("com.composables:icons-lucide:1.1.0")


    // Jetpack DataStore for Settings
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    // libadb: pairing and the TLS connection to this phone's Wireless debugging
    implementation(project(":libadb"))
    // Conscrypt — required for SPAKE2+ key derivation from TLS exporter on Android 11+
    implementation("org.conscrypt:conscrypt-android:2.10.0")
    // sun-security-android — X.509 cert generation for the ADB key
    implementation("com.github.MuntashirAkon:sun-security-android:1.1")

    // Media3 (ExoPlayer) for in-app video playing
    implementation("androidx.media3:media3-exoplayer:1.10.1")
    implementation("androidx.media3:media3-ui:1.10.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
