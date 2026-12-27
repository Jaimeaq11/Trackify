package com.example.trackifyandroidstudio

import java.io.File

/** Qué ha contestado el servidor a una subida. */
sealed interface Respuesta {
    data class Bien(val id: Long = 0) : Respuesta
    /** Sin red, servidor caído o arrancando: más tarde puede ir. */
    data object Reintentar : Respuesta
    /** Hay que volver a entrar; la ruta espera a que lo haga. */
    data object SinSesion : Respuesta
    /** No la va a aceptar nunca. */
    data object Rechazada : Respuesta

    companion object {
        fun de(codigo: Int): Respuesta = when (codigo) {
            in 200..299 -> Bien()
            401 -> SinSesion
            408, 429, in 500..599 -> Reintentar
            else -> Rechazada
        }
    }
}

/** Lo que hace falta del servidor para subir las rutas pendientes. */
interface ServidorRutas {
    fun guardar(ruta: NuevaRutaRequest): Respuesta
    /** Cuántas fotos tiene ya la ruta; null si no se pudo saber. */
    fun cuantasFotos(id: Long): Int?
    fun subirFoto(id: Long, foto: File): Respuesta
}

/** Sube las rutas pendientes de una cuenta con sus fotos y va borrando del móvil lo que ya está arriba. */
class SubidaPendientes(private val almacen: AlmacenRutas, private val servidor: ServidorRutas) {

    /** Devuelve true si queda algo que reintentar. [alAvanzar] se llama al terminar con cada ruta. */
    fun subir(email: String, parar: () -> Boolean = { false }, alAvanzar: () -> Unit = {}): Boolean {
        var quedan = false
        for (pendiente in almacen.de(email).filter { !it.rechazada }) {
            if (parar()) return true
            when (subirUna(pendiente)) {
                Respuesta.Reintentar -> quedan = true
                Respuesta.SinSesion -> return false
                else -> Unit
            }
            alAvanzar()
        }
        return quedan
    }

    private fun subirUna(pendiente: RutaPendiente): Respuesta {
        var actual = pendiente
        val id = actual.idServidor ?: run {
            val ruta = almacen.ruta(actual.clave)
            val respuesta = if (ruta == null) Respuesta.Rechazada else servidor.guardar(ruta)
            if (respuesta !is Respuesta.Bien) {
                if (respuesta == Respuesta.Rechazada) almacen.actualizar(actual.copy(rechazada = true))
                return respuesta
            }
            actual = actual.copy(idServidor = respuesta.id)
            almacen.actualizar(actual)
            respuesta.id
        }

        if (almacen.fotos(actual.clave).isNotEmpty()) {
            // Si una foto llegó pero se perdió la respuesta, el servidor tiene una más de las apuntadas
            val enServidor = servidor.cuantasFotos(id) ?: return Respuesta.Reintentar
            almacen.fotos(actual.clave).take((enServidor - actual.fotosSubidas).coerceAtLeast(0)).forEach { foto ->
                foto.delete()
                actual = actual.copy(fotosSubidas = actual.fotosSubidas + 1)
            }
            almacen.actualizar(actual)
            for (foto in almacen.fotos(actual.clave)) {
                val respuesta = servidor.subirFoto(id, foto)
                if (respuesta == Respuesta.Reintentar || respuesta == Respuesta.SinSesion) return respuesta
                foto.delete()
                if (respuesta is Respuesta.Bien) {
                    actual = actual.copy(fotosSubidas = actual.fotosSubidas + 1)
                    almacen.actualizar(actual)
                }
            }
        }
        almacen.borrar(actual.clave)
        return Respuesta.Bien(id)
    }
}
