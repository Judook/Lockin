plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lockin.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.lockin.app"
        minSdk = 26
        targetSdk = 33
        versionCode = (project.findProperty("versionCodeOverride") as String?)?.toIntOrNull() ?: 28
        versionName = "1.5.4.1.1-lockin"
    }

    signingConfigs {
        create("release") {
            val ksPath = project.findProperty("keystorePath") as String?
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = project.findProperty("storePassword") as String? ?: ""
                keyAlias = project.findProperty("keyAlias") as String? ?: ""
                keyPassword = project.findProperty("keyPassword") as String? ?: ""
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
