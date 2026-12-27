package com.example.trackifyandroidstudio

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Qué rutas faltan por subir, con la opción de borrar alguna. */
class HojaPendientes(private val context: Context, private val alCambiar: () -> Unit) {

    private val hoja = BottomSheetDialog(context)
    private val vista = LayoutInflater.from(context).inflate(R.layout.hoja_pendientes, null)
    private val lista: LinearLayout = vista.findViewById(R.id.listaPendientes)

    fun abrir() {
        pintar()
        hoja.setContentView(vista)
        hoja.show()
    }

    /** También mientras está abierta: una puede terminar de subirse. */
    fun pintar() {
        val rutas = RutasPendientes.lista(context)
        if (rutas.isEmpty()) {
            hoja.dismiss()
            return
        }
        lista.removeAllViews()
        rutas.forEach { ruta ->
            val fila = LayoutInflater.from(context).inflate(R.layout.item_ruta_pendiente, lista, false)
            fila.findViewById<TextView>(R.id.tvPendienteNombre).text = ruta.nombre
            fila.findViewById<TextView>(R.id.tvPendienteDetalle).text = detalle(ruta)
            fila.findViewById<View>(R.id.btnPendienteBorrar).apply {
                contentDescription = "Borrar ${ruta.nombre}"
                setOnClickListener { confirmarBorrar(ruta) }
            }
            lista.addView(fila)
        }
    }

    private fun detalle(ruta: RutaPendiente): String {
        val fotos = when (val n = RutasPendientes.almacen(context).fotos(ruta.clave).size) {
            0 -> null
            1 -> "1 foto"
            else -> "$n fotos"
        }
        return when {
            ruta.idServidor != null -> "Ruta ya subida. Falta: ${fotos ?: "terminar"}"
            else -> listOfNotNull(
                Formato.fechaCercana(ruta.fecha, ruta.horaInicio), Formato.distancia(ruta.distanciaKm), fotos
            ).joinToString(" · ") + if (ruta.rechazada) "\nEl servidor no la ha aceptado" else ""
        }
    }

    private fun confirmarBorrar(ruta: RutaPendiente) {
        val soloFotos = ruta.idServidor != null
        MaterialAlertDialogBuilder(context)
            .setTitle(if (soloFotos) "¿Borrar las fotos sin subir?" else "¿Borrar esta ruta?")
            .setMessage(
                if (soloFotos) "La ruta «${ruta.nombre}» se queda, pero sin las fotos que faltan."
                else "«${ruta.nombre}» solo está en este móvil. Si la borras, no se puede recuperar."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(if (soloFotos) "Borrar fotos" else "Borrar ruta") { _, _ ->
                RutasPendientes.almacen(context).borrar(ruta.clave)
                pintar()
                alCambiar()
            }
            .show()
            .marcarDestructivo()
    }
}
