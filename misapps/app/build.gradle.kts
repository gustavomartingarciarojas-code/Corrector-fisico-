plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ar.trainingwraps.misapps"
    compileSdk = 35

    defaultConfig {
        applicationId = "ar.trainingwraps.misapps"
        minSdk = 30
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"
    }

    // Firma fija: así las próximas versiones se instalan encima sin desinstalar.
    signingConfigs {
        getByName("debug") {
            storeFile = file("firma.jks")
            storePassword = "misapps"
            keyAlias = "misapps"
            keyPassword = "misapps"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
