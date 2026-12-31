package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.res.ColorStateList
import android.view.View
import android.widget.EditText
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import com.google.android.material.textfield.TextInputLayout

/** Cómo está el @usuario que se está escribiendo. */
sealed interface EstadoNombre {
    data object Vacio : EstadoNombre
    data class MalEscrito(val motivo: String) : EstadoNombre
    data object Comprobando : EstadoNombre
    data object Libre : EstadoNombre
    data object Cogido : EstadoNombre
    /** Sin conexión, o el servidor falla. */
    data object SinComprobar : EstadoNombre
}

/** Lo que se dice bajo el campo sin ponerlo en rojo, o null para dejar la ayuda de siempre. */
fun EstadoNombre.nota(nombre: String, propio: String?): String? = when (this) {
    // Con uno propio, borrarlo apaga Guardar: hay que decir por qué
    EstadoNombre.Vacio -> if (propio != null) errorNombreUsuario("") else null
    // Corto es que aún está escribiendo
    is EstadoNombre.MalEscrito -> motivo.takeIf { nombre.length < 3 }
    EstadoNombre.Comprobando -> "Comprobando…"
    EstadoNombre.Libre -> "Está libre".takeIf { nombre != propio }
    EstadoNombre.Cogido, EstadoNombre.SinComprobar -> null
}

/** Sin espacios alrededor, sin la @ de delante y en minúsculas: el teclado los pone solo. */
fun limpiarNombre(escrito: String): String = escrito.trim().removePrefix("@").trim().lowercase()

/**
 * Pregunta si el @usuario está libre al dejar de escribir, no en cada letra. Solo informa: quien decide es el servidor al guardarlo.
 * [pedir] contesta null si no se ha podido saber.
 */
class ComprobadorNombre(
    private val esperar: (ms: Long, accion: () -> Unit) -> Unit,
    private val pedir: (nombre: String, alContestar: (libre: Boolean?) -> Unit) -> Unit,
    private val alCambiar: (EstadoNombre) -> Unit
) {
    private companion object {
        const val ESPERA_MS = 400L
    }

    private var nombre = ""
    /** Sube con cada cambio: las esperas y respuestas que lleguen con otro número ya no cuentan. */
    private var turno = 0

    /** El [propio] cuenta como libre. */
    fun escribir(escrito: String, propio: String? = null) {
        nombre = limpiarNombre(escrito)
        val mio = ++turno
        val error = errorNombreUsuario(nombre)
        when {
            nombre.isEmpty() -> alCambiar(EstadoNombre.Vacio)
            error != null -> alCambiar(EstadoNombre.MalEscrito(error))
            nombre == propio -> alCambiar(EstadoNombre.Libre)
            else -> {
                alCambiar(EstadoNombre.Comprobando)
                esperar(ESPERA_MS) { if (mio == turno) preguntar() }
            }
        }
    }

    fun reintentar() {
        alCambiar(EstadoNombre.Comprobando)
        preguntar()
    }

    private fun preguntar() {
        val mio = ++turno
        pedir(nombre) { libre ->
            if (mio != turno) return@pedir
            alCambiar(
                when (libre) {
                    true -> EstadoNombre.Libre
                    false -> EstadoNombre.Cogido
                    null -> EstadoNombre.SinComprobar
                }
            )
        }
    }
}

/**
 * El campo del @usuario, igual al entrar en la comunidad y en Editar perfil: comprueba lo que se escribe y lo dice en el propio campo.
 * [propio] es el que tiene ahora, o null si aún no tiene. [alCambiar] avisa para activar o apagar el botón de la pantalla.
 */
class CampoUsuario(
    private val pantalla: Activity,
    private val campo: TextInputLayout,
    private val texto: EditText,
    private val btnReintentar: View,
    private val propio: () -> String? = { null },
    private val alCambiar: () -> Unit
) {
    private var estado: EstadoNombre = EstadoNombre.Vacio
    private val ayuda = campo.helperText
    private val colorAyuda = ColorStateList.valueOf(campo.helperTextCurrentTextColor)

    private val comprobador = ComprobadorNombre(
        esperar = { ms, accion -> texto.postDelayed({ if (!pantalla.isDestroyed) accion() }, ms) },
        pedir = { nombre, alContestar ->
            RetrofitClient.comunidad.nombreLibre(nombre)
                .responder(pantalla, alFallar = { alContestar(null) }) { alContestar(it?.libre) }
        },
        alCambiar = ::cambiar
    )

    val nombre get() = limpiarNombre(texto.text?.toString().orEmpty())
    val libre get() = estado == EstadoNombre.Libre

    init {
        texto.doAfterTextChanged { revisar() }
        btnReintentar.setOnClickListener { comprobador.reintentar() }
    }

    fun revisar() = comprobador.escribir(texto.text?.toString().orEmpty(), propio())

    /** Estaba libre al escribirlo, pero el servidor no lo ha aceptado al guardar. */
    fun rechazar(motivo: String) {
        cambiar(EstadoNombre.Cogido)
        campo.error = motivo
    }

    private fun cambiar(nuevo: EstadoNombre) {
        // Sin volver a empezar la rueda ni el aviso en cada letra. Libre sí: puede haber pasado a ser el propio
        val sigueIgual = nuevo == estado && nuevo != EstadoNombre.Libre
        estado = nuevo
        if (!sigueIgual) pintar()
        alCambiar()
    }

    private fun pintar() {
        val verde = ContextCompat.getColorStateList(pantalla, R.color.estado_listo)
        val nuevoLibre = libre && nombre != propio()
        campo.error = null
        val nota = estado.nota(nombre, propio())
        campo.helperText = nota ?: ayuda
        campo.setHelperTextColor(if (nuevoLibre) verde else colorAyuda)
        when (val e = estado) {
            is EstadoNombre.MalEscrito -> if (nota == null) campo.error = e.motivo
            EstadoNombre.Cogido -> campo.error = "Ya está cogido, prueba con otro"
            EstadoNombre.SinComprobar -> campo.error = "No se ha podido comprobar"
            else -> Unit
        }
        btnReintentar.isVisible = estado == EstadoNombre.SinComprobar

        campo.endIconMode = if (estado == EstadoNombre.Comprobando || nuevoLibre) TextInputLayout.END_ICON_CUSTOM else TextInputLayout.END_ICON_NONE
        if (nuevoLibre) {
            campo.setEndIconDrawable(R.drawable.ic_hecho)
            campo.setEndIconTintList(verde)
            campo.endIconContentDescription = null
        } else if (estado == EstadoNombre.Comprobando) {
            campo.endIconDrawable = rueda()
            campo.endIconContentDescription = null // ya lo dice el texto
        }
    }

    private fun rueda() = IndeterminateDrawable.createCircularDrawable(
        pantalla,
        CircularProgressIndicatorSpec(
            pantalla, null, 0, com.google.android.material.R.style.Widget_Material3_CircularProgressIndicator_ExtraSmall
        ).apply { indicatorColors = intArrayOf(ContextCompat.getColor(pantalla, R.color.azul_texto)) }
    )
}
