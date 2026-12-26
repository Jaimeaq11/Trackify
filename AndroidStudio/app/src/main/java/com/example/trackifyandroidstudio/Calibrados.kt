package com.example.trackifyandroidstudio

import android.content.Context

/**
 * Dispositivos (por serie) que este móvil ha visto terminar la calibración. El dispositivo no dice si
 * lo está, así que se apunta con sus respuestas. Va con los ajustes: cerrar sesión no lo borra.
 */
object Calibrados {

    private const val SERIES = "dispositivos_calibrados"

    private fun prefs(context: Context) = context.getSharedPreferences("trackify_ajustes", Context.MODE_PRIVATE)

    private fun series(context: Context): Set<String> =
        prefs(context).getStringSet(SERIES, emptySet()).orEmpty().toSet()

    fun contiene(context: Context, serie: String): Boolean = serie.uppercase() in series(context)

    fun apuntar(context: Context, serie: String, evento: String) = guardar(context, tras(evento, serie, series(context)))

    /** Al vincularlo a una moto hay que calibrarlo en ella, aunque ya lo estuviera en otra. */
    fun quitar(context: Context, serie: String) = guardar(context, series(context) - serie.uppercase())

    private fun guardar(context: Context, series: Set<String>) {
        prefs(context).edit().putStringSet(SERIES, series).apply()
    }

    /** El paso 1 borra en el dispositivo la calibración anterior: hasta acabar el 2 no está calibrado. */
    internal fun tras(evento: String, serie: String, calibrados: Set<String>): Set<String> = when (evento) {
        "CAL_OK_1" -> calibrados - serie.uppercase()
        "CAL_OK_2" -> calibrados + serie.uppercase()
        else -> calibrados
    }
}
