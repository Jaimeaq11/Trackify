package com.example.trackifyandroidstudio

import android.content.Context

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("trackify_prefs", Context.MODE_PRIVATE)

    fun guardarSesion(
        token: String,
        nombre: String,
        email: String,
        pais: String = "",
        biografia: String = "",
        fotoUri: String = "",
        onboardingCompletado: Boolean = true
    ) {
        prefs.edit()
            .putString("JWT_TOKEN", token)
            .putString("USER_NOMBRE", nombre)
            .putString("USER_EMAIL", email)
            .putString("USER_PAIS", pais)
            .putString("USER_BIO", biografia)
            .putString("USER_FOTO", fotoUri)
            .putBoolean("ONBOARDING_COMPLETADO", onboardingCompletado)
            .apply()
    }

    fun actualizarPerfilLocal(
        nombre: String,
        pais: String,
        biografia: String,
        fotoUri: String,
        onboardingCompletado: Boolean = true
    ) {
        prefs.edit()
            .putString("USER_NOMBRE", nombre)
            .putString("USER_PAIS", pais)
            .putString("USER_BIO", biografia)
            .putString("USER_FOTO", fotoUri)
            .putBoolean("ONBOARDING_COMPLETADO", onboardingCompletado)
            .apply()
    }

    fun obtenerToken(): String? = prefs.getString("JWT_TOKEN", null)

    fun obtenerNombre(): String = prefs.getString("USER_NOMBRE", "") ?: ""

    fun obtenerEmail(): String = prefs.getString("USER_EMAIL", "") ?: ""

    fun obtenerPais(): String = prefs.getString("USER_PAIS", "") ?: ""

    fun obtenerBiografia(): String = prefs.getString("USER_BIO", "") ?: ""

    fun obtenerFotoUri(): String = prefs.getString("USER_FOTO", "") ?: ""

    fun isOnboardingCompletado(): Boolean = prefs.getBoolean("ONBOARDING_COMPLETADO", false)

    // ---------- Dispositivos Trackify vinculados a la cuenta ----------
    // Se guardan en local para poder conectar sin red (p. ej. en plena montaña).

    /** Series (p. ej. "A1B2C3") de los dispositivos propios. */
    fun guardarDispositivos(series: Set<String>) {
        prefs.edit().putStringSet("DISPOSITIVOS", series.map { it.uppercase() }.toSet()).apply()
    }

    fun obtenerDispositivos(): Set<String> = prefs.getStringSet("DISPOSITIVOS", emptySet())?.toSet() ?: emptySet()

    fun añadirDispositivo(serie: String) = guardarDispositivos(obtenerDispositivos() + serie.uppercase())

    fun quitarDispositivo(serie: String) = guardarDispositivos(obtenerDispositivos() - serie.uppercase())

    fun cerrarSesion() {
        prefs.edit().clear().apply()
    }
}