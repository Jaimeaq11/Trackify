plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.trackifyandroidstudio"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.jaimeaq.trackify"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        // Debug (el ▶ de Android Studio): servidor local del sobremesa en la red de casa
        debug {
            buildConfigField("String", "URL_SERVIDOR", "\"http://192.168.1.45:8080/\"")
        }
        // Release (GitHub Releases y Play Store): servidor de Render
        release {
            buildConfigField("String", "URL_SERVIDOR", "\"https://trackify-sc4j.onrender.com/\"")
            optimization {
                enable = false
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    // Panel para recortar/encuadrar la foto de perfil (zoom, mover, girar)
    implementation("com.vanniktech:android-image-cropper:4.7.0")

    // Carga de imágenes (foto de perfil de Google por URL y fotos locales)
    implementation("io.coil-kt:coil:2.7.0")

    // Mapa OpenStreetMap para la trazada de la ruta (gratis, sin API key)
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    // Inicio de sesión con Google (Credential Manager)
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}