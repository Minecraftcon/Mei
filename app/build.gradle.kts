plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.shado.localai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.shado.localai"
        minSdk = 26
        targetSdk = 34
        // CI overrides these (VERSION_CODE from the workflow run number);
        // local builds keep the defaults.
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "1.0"
    }

    // CI provides the signing keystore explicitly (ANDROID_KEYSTORE_PATH);
    // local builds fall back to the standard debug keystore.
    val ciKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    signingConfigs {
        if (ciKeystorePath != null) {
            create("ci") {
                storeFile = file(ciKeystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        release {
            applicationIdSuffix = ".release"
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (ciKeystorePath != null) signingConfigs.getByName("ci") else signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    // Per-ABI APKs (no universal APK): each release asset carries only that
    // arch's native libs (proot/toold/termux/...). gradle install<Variant>
    // still picks the right split for the connected device.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }
}

composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.4.0-alpha15")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.composables:icons-lucide:1.0.0")

    val markwonVersion = "4.6.2"
    implementation("io.noties.markwon:core:$markwonVersion")
    implementation("io.noties.markwon:ext-strikethrough:$markwonVersion")
    implementation("io.noties.markwon:ext-tables:$markwonVersion")
    implementation("io.noties.markwon:ext-latex:$markwonVersion")
    implementation("io.noties.markwon:inline-parser:$markwonVersion")
    implementation("io.noties.markwon:html:$markwonVersion")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val cameraxVersion = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    implementation("io.github.Rosemoe.sora-editor:editor:0.23.6")

    implementation("org.mozilla.geckoview:geckoview:135.0.20250216192613")

    // Terminal emulator parser for faithful rendering of command output
    // (cursor movements, \r redraws). Experiment on branch `test`.
    implementation(project(":terminal-emulator"))
    // TerminalView widget used by the Alpine terminal dialog (real PTY session).
    implementation(project(":terminal-view"))

    debugImplementation("androidx.compose.ui:ui-tooling")

    // PDF text layer / outline / vector annotation (pinned: >=2.0.26 pulls a
    // much larger BouncyCastle and roughly doubles this dependency's size).
    implementation("com.tom-roush:pdfbox-android:2.0.25.0")

    testImplementation("junit:junit:4.13.2")
}
