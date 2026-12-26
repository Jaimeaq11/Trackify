package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * El ahorro de batería del móvil: con él puesto, algunos (Xiaomi, comprobado) dejan de dar datos a la app a
 * los pocos minutos de apagar la pantalla, aunque haya servicio en primer plano, y la ruta se corta.
 * La app no puede quitarlo sola: solo avisar y llevar al ajuste.
 */
object AhorroBateria {

    /** En Xiaomi también vale: su "Sin restricciones" mete la app en esta misma lista de Android. */
    fun activo(context: Context): Boolean =
        !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** Xiaomi, Redmi y POCO tienen una pantalla propia con solo este ajuste. */
    private val esXiaomi = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    /**
     * Hasta Android 11 la ficha de la app no siempre deja quitarlo (en Huawei sale desactivado): se hace en la
     * lista de Android con todas las apps. Desde Android 12 sí está en la ficha, como «Sin restricciones».
     */
    val seQuitaEnLista = !esXiaomi && Build.VERSION.SDK_INT < Build.VERSION_CODES.S

    // El nombre de la opción cambia con la marca: «Permitir» en Huawei, «No optimizar» en Android puro
    private const val PASOS_LISTA =
        "En «Todas las aplicaciones», busca Trackify y elige «Permitir» o «No optimizar»."

    fun abrirAjuste(activity: Activity) {
        if (seQuitaEnLista) {
            try {
                activity.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                // La lista es de Android y no dice qué hay que hacer en ella
                Toast.makeText(activity, PASOS_LISTA, Toast.LENGTH_LONG).show()
                return
            } catch (_: ActivityNotFoundException) {
                // Sin esa lista: se abre la ficha de la app
            }
        }
        if (esXiaomi) {
            val directo = Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
                .putExtra("package_name", activity.packageName)
                .putExtra("package_label", activity.getString(R.string.app_name))
            try {
                activity.startActivity(directo)
                return
            } catch (_: ActivityNotFoundException) {
                // Una versión sin esa pantalla: se abre la de la app
            } catch (_: SecurityException) {
            }
        }
        abrirAjustesApp(activity)
    }

    /**
     * Al volver del ajuste: Xiaomi tarda cerca de 1 s en aplicarlo, así que se mira varias veces.
     * [alTerminar] recibe true en cuanto el ahorro esté quitado, o false si pasados unos 3 s sigue puesto.
     */
    fun comprobarAlVolver(vista: View, intentos: Int = 12, alTerminar: (quitado: Boolean) -> Unit) {
        val quitado = !activo(vista.context)
        if (quitado || intentos == 0) alTerminar(quitado)
        else vista.postDelayed({
            if (vista.isAttachedToWindow) comprobarAlVolver(vista, intentos - 1, alTerminar)
        }, 250)
    }

    fun abrirAjustesApp(activity: Activity) = activity.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
    )

    /** Pop up antes de empezar una ruta con el ahorro puesto. Cerrarlo con atrás no hace nada. */
    fun preguntar(context: Context, alCambiar: () -> Unit, alSeguir: () -> Unit) {
        val vista = LayoutInflater.from(context).inflate(R.layout.dialogo_bateria, null)
        val como = when {
            esXiaomi -> "Elige «Sin restricciones» para Trackify."
            seQuitaEnLista -> PASOS_LISTA
            else -> "Entra en «Batería» y elige «Sin restricciones»."
        }
        vista.findViewById<TextView>(R.id.tvBateriaTexto).text =
            "El ahorro de batería puede parar la grabación con la pantalla apagada. $como"
        val dialogo = MaterialAlertDialogBuilder(context).setView(vista).show()
        vista.findViewById<View>(R.id.btnBateriaCambiar).setOnClickListener {
            dialogo.dismiss()
            alCambiar()
        }
        vista.findViewById<View>(R.id.btnBateriaSeguir).setOnClickListener {
            dialogo.dismiss()
            alSeguir()
        }
    }
}
