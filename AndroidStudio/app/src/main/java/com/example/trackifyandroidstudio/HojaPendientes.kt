package com.example.trackifyandroidstudio

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.IOException

/** Qué rutas faltan por subir o publicar, con la opción de borrar alguna. */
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
                contentDescription = when {
                    ruta.noPublicada -> "Quitar el aviso de ${ruta.nombre}"
                    ruta.idServidor != null && ruta.publicar -> "No publicar ${ruta.nombre}"
                    else -> "Borrar ${ruta.nombre}"
                }
                // Ya está guardada: solo se quita el aviso
                setOnClickListener { if (ruta.noPublicada) borrar(ruta) else confirmarBorrar(ruta) }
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
            ruta.noPublicada -> "Está guardada, pero solo la ves tú. Puedes publicarla en Editar ruta"
            ruta.idServidor != null -> "Ruta ya subida. Falta: " +
                (listOfNotNull(fotos, "publicarla".takeIf { ruta.publicar }).joinToString(" y ").ifEmpty { "terminar" })
            else -> listOfNotNull(
                Formato.fechaCercana(ruta.fecha, ruta.horaInicio), Formato.distancia(ruta.distanciaKm), fotos
            ).joinToString(" · ") + if (ruta.rechazada) "\nEl servidor no la ha aceptado" else ""
        }
    }

    private fun confirmarBorrar(ruta: RutaPendiente) {
        when {
            ruta.idServidor == null -> confirmar(
                "¿Borrar esta ruta?",
                "«${ruta.nombre}» solo está en este móvil. Si la borras, no se puede recuperar.",
                "Borrar ruta"
            ) { borrarSinSubir(ruta) }
            ruta.publicar -> confirmar(
                "¿No publicar esta ruta?",
                "La ruta se queda, pero sin publicar." +
                    if (RutasPendientes.almacen(context).fotos(ruta.clave).isEmpty()) "" else " Las fotos que faltan se subirán igual.",
                "No publicar"
            ) { noPublicar(ruta) }
            else -> confirmar(
                "¿Borrar las fotos sin subir?",
                "La ruta «${ruta.nombre}» se queda, pero sin las fotos que faltan.",
                "Borrar fotos"
            ) { borrar(ruta) }
        }
    }

    private fun confirmar(titulo: String, mensaje: String, boton: String, alAceptar: () -> Unit) {
        MaterialAlertDialogBuilder(context)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(boton) { _, _ -> alAceptar() }
            .show()
            .marcarDestructivo()
    }

    private fun borrar(ruta: RutaPendiente) {
        RutasPendientes.almacen(context).borrar(ruta.clave)
        repintar()
    }

    /** Con el diálogo abierto puede haber terminado de subirse, y entonces ya no está solo en el móvil. */
    private fun borrarSinSubir(ruta: RutaPendiente) = cambiarFicha { almacen ->
        if (!almacen.borrarSinSubir(ruta.clave)) {
            val yaTerminada = almacen.pendiente(ruta.clave) == null
            avisar(
                if (yaTerminada && ruta.publicar) "La ruta ya se ha subido, y puede que publicado. Puedes eliminarla desde Rutas."
                else "La ruta ya se ha subido. Puedes eliminarla desde Rutas."
            )
        }
        RutasPendientes.subir(context)
    }

    private fun noPublicar(ruta: RutaPendiente) = cambiarFicha { almacen ->
        almacen.noPublicar(ruta)
        RutasPendientes.subir(context)
    }

    /** Sin espacio en el móvil no se puede escribir la ficha: se queda como estaba, y hay que decirlo. */
    private fun cambiarFicha(cambio: (AlmacenRutas) -> Unit) {
        try {
            cambio(RutasPendientes.almacen(context))
        } catch (_: IOException) {
            avisar("No se ha podido cambiar. Libera espacio en el móvil e inténtalo de nuevo.")
        }
        repintar()
    }

    private fun avisar(texto: String) = Toast.makeText(context, texto, Toast.LENGTH_LONG).show()

    private fun repintar() {
        pintar()
        alCambiar()
    }
}
