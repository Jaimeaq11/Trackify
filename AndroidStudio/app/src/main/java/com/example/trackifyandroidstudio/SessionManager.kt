package com.example.trackifyandroidstudio

import android.content.Context

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("trackify_prefs", Context.MODE_PRIVATE)

    fun guardarSesion(token: String, nombre: String, email: String) {
        prefs.edit()
            .putString("JWT_TOKEN", token)
            .putString("USER_NOMBRE", nombre)
            .putString("USER_EMAIL", email)
            .apply()
    }

    fun obtenerToken(): String? = prefs.getString("JWT_TOKEN", null)

    fun obtenerNombre(): String = prefs.getString("USER_NOMBRE", "Piloto") ?: "Piloto"

    fun cerrarSesion() {
        prefs.edit().clear().apply()
    }
}