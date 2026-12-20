import java.util.Properties

// AGP 9 compila Kotlin de serie: no hace falta el plugin org.jetbrains.kotlin.android.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firma de las versiones publicadas. La clave vive FUERA del repo (~/.offlock-signing en el
// ordenador, montada en /signing dentro del contenedor por ./dev). Sin ella, release sale sin firmar.
val releaseKey = Properties().apply {
    val f = file("/signing/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.diego.offlock"
    compileSdk {
        // 37.1: versión menor de Android 17 que exige el Compose actual
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.diego.offlock"
        minSdk = 29
        targetSdk = 37
        versionCode = 10
        versionName = "0.5.5"
    }

    signingConfigs {
        if (!releaseKey.isEmpty) create("release") {
            storeFile = file("/signing/" + releaseKey.getProperty("storeFile"))
            storePassword = releaseKey.getProperty("storePassword")
            keyAlias = releaseKey.getProperty("keyAlias")
            keyPassword = releaseKey.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            // R8: quita el código que no se usa (la APK pasa de ~15 MB a unos pocos).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            // Con la misma clave que release, las pruebas se instalan encima de la versión de
            // Obtainium sin desinstalar. Sin la clave (otro ordenador), la de depuración de siempre.
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
    }

    // App personal solo en español: textos directamente en el código, sin traducciones.
    lint {
        disable += setOf("HardcodedText", "SetTextI18n")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Compose + Material 3. El BOM fija versiones compatibles entre sí.
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.1")
    // Formas que se transforman unas en otras (Material 3 Expressive): el candado del inicio.
    implementation("androidx.graphics:graphics-shapes:1.1.0")
}
