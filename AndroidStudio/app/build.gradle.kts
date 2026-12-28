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
        versionCode = 6
        versionName = "1.6"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // El mapa trae código nativo para cada procesador: solo los de los móviles (los x86 son de emuladores)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // Comprimido dentro de la APK: se descarga de GitHub y pesa menos de la mitad
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        // Debug (el ▶ de Android Studio): servidor local del PC donde se compila, en la red de casa.
        // Si cambia una IP, cambiarla también en src/debug/res/xml/network_security_config.xml
        debug {
            val ipServidor = when (System.getenv("COMPUTERNAME")) {
                "LENOVOJAIME" -> "192.168.1.41" // portátil
                else -> "192.168.1.45" // sobremesa
            }
            buildConfigField("String", "URL_SERVIDOR", "\"http://$ipServidor:8080/\"")
            // Nombre bajo el icono, para no confundirla con la release (se pone en src/debug/AndroidManifest.xml)
            manifestPlaceholders["nombreApp"] = when (System.getenv("COMPUTERNAME")) {
                "LENOVOJAIME" -> "Pruebas portátil"
                else -> "Pruebas PC"
            }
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
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    // Carga de imágenes (foto de perfil de Google por URL y fotos locales)
    implementation("io.coil-kt:coil:2.7.0")

    // Mapa de la trazada: MapLibre con datos de OpenFreeMap (gratis, sin clave). La variante OpenGL va también
    // en móviles antiguos; la normal pide Vulkan
    implementation("org.maplibre.gl:android-sdk-opengl:13.8.1")

    // Subir las rutas guardadas sin conexión cuando vuelva internet, también con la app cerrada
    implementation("androidx.work:work-runtime:2.10.5")

    // Inicio de sesión con Google (Credential Manager)
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}