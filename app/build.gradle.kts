// AGP 9 compila Kotlin de serie: no hace falta el plugin org.jetbrains.kotlin.android.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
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
        versionCode = 4
        versionName = "0.4"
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
