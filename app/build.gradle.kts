plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.sensores"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.sensores"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

