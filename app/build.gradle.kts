plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Firma opcional desde variables de entorno (secretos de GitHub). Sin ellas se usa la clave debug.
val keystore: String? = System.getenv("SIGNING_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "pe.punto.widgets"
    compileSdk = 35

    defaultConfig {
        applicationId = "pe.punto.widgets"
        minSdk = 31
        targetSdk = 35
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = "0.4.$versionCode"
    }

    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = System.getenv("SIGNING_ALIAS")
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
}

dependencies {
    // motor de JavaScript para los plugins con código (única librería externa)
    implementation("org.mozilla:rhino:1.7.15.1")
    testImplementation("junit:junit:4.13.2")
}
