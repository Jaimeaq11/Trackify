package com.example.trackifyandroidstudio

import android.content.Context
import com.example.trackifyandroidstudio.DialogoEspera.Boton

/** Cómo va la búsqueda de señal GPS antes de empezar la ruta. */
enum class PasoUbicacion { BUSCANDO, ENCONTRADA, UBICACION_APAGADA, SIN_CONEXION }

fun pasoUbicacion(fuente: FuenteTelemetria): PasoUbicacion = when {
    fuente.conGps -> PasoUbicacion.ENCONTRADA
    fuente.origen == Origen.MOVIL -> if (fuente.apagada) PasoUbicacion.UBICACION_APAGADA else PasoUbicacion.BUSCANDO
    fuente.lista -> PasoUbicacion.BUSCANDO
    else -> PasoUbicacion.SIN_CONEXION
}

/**
 * Pop up entre "Iniciar ruta" y la ruta: espera a que el GPS (del móvil o del dispositivo) tenga señal
 * y entonces la empieza, para no grabar un rato sin posición. Se puede empezar sin ella (un garaje).
 * [appDelante]: solo se empieza con la app a la vista, porque Android no deja arrancar el servicio de
 * grabación desde segundo plano; al volver, la pantalla llama a [comprobar].
 */
class BusquedaUbicacion(
    context: Context,
    private val fuente: FuenteTelemetria,
    private val appDelante: () -> Boolean,
    private val alEmpezar: () -> Unit,
    private val alActivar: () -> Unit,
    private val alReintentar: () -> Unit
) : ObservadorFuente {

    private val dialogo = DialogoEspera(context, R.drawable.ic_ubicacion)
    private var pasoPintado: PasoUbicacion? = null
    private var buscando = false

    fun empezar() {
        buscando = true
        fuente.empezar()
        fuente.añadirObservador(this) // avisa del estado al momento: pinta o empieza ya
    }

    override fun onEstadoFuente(fuente: FuenteTelemetria) = comprobar()
    override fun onTelemetria(telemetria: Telemetria) = comprobar()

    fun comprobar() {
        if (!buscando) return
        val paso = pasoUbicacion(fuente)
        if (paso == PasoUbicacion.ENCONTRADA && appDelante()) {
            terminar(alEmpezar)
            return
        }
        // Llegan muchos datos por segundo: solo se repinta si cambia algo
        if (paso == pasoPintado) return
        pasoPintado = paso
        when (paso) {
            PasoUbicacion.BUSCANDO, PasoUbicacion.ENCONTRADA -> dialogo.esperando(
                "Buscando ubicación",
                "Mejor al aire libre, con el cielo despejado",
                Boton("Empezar sin GPS") { terminar(alEmpezar) },
                Boton("Cancelar") { cancelar() }
            )
            // Al activarla, el pop up vuelve solo a buscar
            PasoUbicacion.UBICACION_APAGADA -> dialogo.fallo(
                "Ubicación desactivada",
                "Actívala para grabar la ruta con el móvil.",
                Boton("Activar", alActivar),
                Boton("Cancelar") { cancelar() }
            )
            PasoUbicacion.SIN_CONEXION -> dialogo.fallo(
                "Dispositivo sin conexión",
                "Se ha perdido la conexión con tu dispositivo.",
                Boton("Reintentar") { terminar(alReintentar) },
                Boton("Cerrar") { cancelar() }
            )
        }
    }

    /** Deja de buscar sin empezar la ruta. */
    fun cancelar() {
        if (buscando) terminar { fuente.parar() }
    }

    private fun terminar(despues: () -> Unit) {
        buscando = false
        fuente.quitarObservador(this)
        dialogo.cerrar()
        despues()
    }
}
