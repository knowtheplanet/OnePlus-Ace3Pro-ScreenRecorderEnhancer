plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.nanguage.audiocaptureunlock"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.nanguage.audiocaptureunlock"
        minSdk = 29
        targetSdk = 34
        versionCode = 16
        versionName = "2.0.14"
    }

    buildTypes {
        release {
            // Keep hook class names stable for LSPosed.
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        resources {
            excludes += "/META-INF/**"
        }
    }
}

dependencies {
    // XposedBridge API, compile-time only. LSPosed provides it at runtime.
    compileOnly(files("libs/api-82.jar"))
}
