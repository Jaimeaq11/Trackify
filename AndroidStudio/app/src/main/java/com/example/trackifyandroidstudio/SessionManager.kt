package com.example.trackifyandroidstudio

import android.content.Context
import com.google.gson.Gson

/** Sin correo guardado no se sabe de quién era lo que haya, así que cuenta como otra. */
fun esOtraCuenta(correoGuardado: String?, correo: String) = !correoGuardado?.trim().equals(correo.trim(), ignoreCase = true)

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
        // El enlace de verificación puede abrir otra cuenta sin haber cerrado la anterior
        if (esOtraCuenta(prefs.getString("USER_EMAIL", null), email)) cerrarSesion()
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

    fun guardarPerfil(datos: DatosPerfil) =
        actualizarPerfilLocal(datos.nombre, datos.pais, datos.biografia, datos.fotoURL)

    fun obtenerPerfil() = DatosPerfil(obtenerNombre(), obtenerPais(), obtenerBiografia(), obtenerFotoUri())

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

    // ---------- Comunidad ----------

    /** Lo último que ha dicho el servidor: solo para decidir qué se ofrece. Quien manda es él. */
    fun guardarEnComunidad(dentro: Boolean, nombreUsuario: String? = null, publica: Boolean = false) {
        prefs.edit()
            .putBoolean("EN_COMUNIDAD", dentro)
            .putString("NOMBRE_USUARIO", nombreUsuario)
            .putBoolean("CUENTA_PUBLICA", publica)
            .apply()
    }

    /** Sin la @; null si no está en la comunidad. */
    fun nombreUsuario(): String? = prefs.getString("NOMBRE_USUARIO", null).takeIf { enComunidad() }

    fun enComunidad(): Boolean = prefs.getBoolean("EN_COMUNIDAD", false)

    fun cuentaPublica(): Boolean = prefs.getBoolean("CUENTA_PUBLICA", false)

    // ---------- Motos de la cuenta (para saber si hay que pedir una antes de grabar) ----------

    /** En el orden de la lista del servidor. Con los nombres se puede elegir moto también sin conexión. */
    fun guardarMotos(motos: List<MotoResponse>) {
        prefs.edit()
            .putString("MOTOS", motos.joinToString(",") { it.id.toString() })
            .putString("MOTOS_NOMBRES", Gson().toJson(motos.map { it.nombre.ifBlank { "${it.marca} ${it.modelo}" } }))
            .apply()
    }

    /** Id y nombre de cada una; null si no se han cargado nunca. */
    fun obtenerMotosConNombre(): List<Pair<Long, String>>? {
        val ids = obtenerMotos() ?: return null
        val nombres = Gson().fromJson(prefs.getString("MOTOS_NOMBRES", "[]"), Array<String>::class.java)
        return ids.mapIndexed { i, id -> id to (nombres.getOrNull(i) ?: "Moto ${i + 1}") }
    }

    /** null si todavía no se han cargado nunca (p. ej. sin red desde que se inició sesión). */
    fun obtenerMotos(): List<Long>? =
        prefs.getString("MOTOS", null)?.split(",")?.mapNotNull { it.toLongOrNull() }

    fun guardarUltimaMotoMovil(id: Long) {
        prefs.edit().putLong("ULTIMA_MOTO_MOVIL", id).apply()
    }

    fun obtenerUltimaMotoMovil(): Long? =
        if (prefs.contains("ULTIMA_MOTO_MOVIL")) prefs.getLong("ULTIMA_MOTO_MOVIL", 0L) else null

    fun cerrarSesion() {
        prefs.edit().clear().apply()
        Comunidad.olvidar()
    }
}