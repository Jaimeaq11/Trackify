package com.example.trackifyandroidstudio

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate

/**
 * Preferencias de la app en este móvil (pantalla de Ajustes). Van en un fichero aparte del de
 * [SessionManager] para que cerrar sesión no las borre.
 */
object Ajustes {

    private const val MODO_OSCURO = "modo_oscuro"
    private const val PANTALLA_ENCENDIDA = "pantalla_encendida"

    private const val ORIGEN_ELEGIDO = "origen_elegido"
    private const val AHORRO_ACEPTADO = "ahorro_aceptado"
    private const val AVISO_MOTO_CERRADO = "aviso_moto_cerrado"
    private const val AVISO_GPX_VISTO = "aviso_gpx_visto"
    private const val VISIBILIDAD_NUEVAS = "visibilidad_nuevas"

    private fun prefs(context: Context) = context.getSharedPreferences("trackify_ajustes", Context.MODE_PRIVATE)

    fun modoOscuro(context: Context): Boolean = prefs(context).getBoolean(MODO_OSCURO, true)

    /** Guarda el modo y lo aplica: Android rehace las pantallas abiertas con los colores nuevos. */
    fun guardarModoOscuro(context: Context, oscuro: Boolean) {
        prefs(context).edit().putBoolean(MODO_OSCURO, oscuro).apply()
        aplicarTema(context)
    }

    /** Si la pantalla se queda encendida mientras se graba una ruta. */
    fun pantallaEncendida(context: Context): Boolean = prefs(context).getBoolean(PANTALLA_ENCENDIDA, true)

    fun guardarPantallaEncendida(context: Context, encendida: Boolean) {
        prefs(context).edit().putBoolean(PANTALLA_ENCENDIDA, encendida).apply()
    }

    /** Lo último elegido en Telemetría (Móvil / Dispositivo); null si nunca ha elegido. */
    fun origenElegido(context: Context): Origen? = origenDesdeTexto(prefs(context).getString(ORIGEN_ELEGIDO, null))

    fun guardarOrigenElegido(context: Context, origen: Origen) {
        prefs(context).edit().putString(ORIGEN_ELEGIDO, origen.name).apply()
    }

    /** Ha elegido "Empezar igualmente" con el ahorro de batería puesto: ya no se le vuelve a preguntar. */
    fun ahorroAceptado(context: Context): Boolean = prefs(context).getBoolean(AHORRO_ACEPTADO, false)

    fun guardarAhorroAceptado(context: Context, aceptado: Boolean) {
        prefs(context).edit().putBoolean(AHORRO_ACEPTADO, aceptado).apply()
    }

    /** Ha cerrado el aviso de añadir la moto: no vuelve a salir en esa cuenta. */
    fun avisoMotoCerrado(context: Context, email: String): Boolean =
        email in prefs(context).getStringSet(AVISO_MOTO_CERRADO, emptySet()).orEmpty()

    fun cerrarAvisoMoto(context: Context, email: String) {
        val cuentas = prefs(context).getStringSet(AVISO_MOTO_CERRADO, emptySet()).orEmpty()
        prefs(context).edit().putStringSet(AVISO_MOTO_CERRADO, cuentas + email).apply()
    }

    /** Ya ha exportado un GPX sabiendo que lleva el recorrido exacto: no se le vuelve a avisar. */
    fun avisoGpxVisto(context: Context): Boolean = prefs(context).getBoolean(AVISO_GPX_VISTO, false)

    fun guardarAvisoGpxVisto(context: Context) {
        prefs(context).edit().putBoolean(AVISO_GPX_VISTO, true).apply()
    }

    /** Quién ve las rutas que se guarden a partir de ahora, si no se elige otra cosa. Cada cuenta, lo suyo. */
    fun visibilidadNuevas(context: Context): Visibilidad = visibilidadElegida(context) ?: Visibilidad(true, true)

    /** null si en este móvil no se ha elegido ni ha llegado del servidor. */
    fun visibilidadElegida(context: Context, email: String = SessionManager(context).obtenerEmail()): Visibilidad? =
        visibilidadDesdeTexto(prefs(context).getString(claveVisibilidad(email), null))

    /** [sinSubir]: el servidor aún no la tiene, y hasta entonces manda la de este móvil. */
    fun guardarVisibilidadNuevas(
        context: Context, visibilidad: Visibilidad, sinSubir: Boolean, email: String = SessionManager(context).obtenerEmail()
    ) {
        prefs(context).edit()
            .putString(claveVisibilidad(email), visibilidad.aTexto())
            .putBoolean(claveSinSubir(email), sinSubir)
            .apply()
    }

    fun visibilidadSinSubir(context: Context): Boolean =
        prefs(context).getBoolean(claveSinSubir(SessionManager(context).obtenerEmail()), false)

    private fun claveVisibilidad(email: String) = "${VISIBILIDAD_NUEVAS}_${email.lowercase()}"

    private fun claveSinSubir(email: String) = "${claveVisibilidad(email)}_sin_subir"

    fun aplicarTema(context: Context) {
        val oscuro = modoOscuro(context)
        // En Android 12+ el sistema también lo recuerda: así la pantalla de arranque sale ya con el
        // tema de la app y no con el del móvil (sin pantallazo blanco al abrir)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java)
                ?.setApplicationNightMode(if (oscuro) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
        }
        AppCompatDelegate.setDefaultNightMode(
            if (oscuro) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    /** Si [context] (una pantalla) se está pintando en oscuro. */
    fun temaOscuro(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
