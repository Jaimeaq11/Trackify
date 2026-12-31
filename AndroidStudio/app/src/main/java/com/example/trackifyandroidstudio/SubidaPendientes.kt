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
    /** La ruta ya no está en el servidor: no hay nada que publicar ni que retirar. */
    data object NoExiste : Respuesta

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
    /** Publicar dos veces la misma ruta no la duplica. */
    fun publicar(id: Long, ensenarInclinacion: Boolean): Respuesta
    /** Vale también si no estaba publicada. */
    fun dejarDePublicar(id: Long): Respuesta
    /** Sin [id], la busca por la clave; si no está, nada que hacer. */
    fun eliminar(clave: String, id: Long?): Respuesta
}

/** Sube las rutas pendientes de una cuenta con sus fotos, publica las que toquen y va borrando del móvil lo que ya está arriba. */
class SubidaPendientes(private val almacen: AlmacenRutas, private val servidor: ServidorRutas) {

    /** Devuelve true si queda algo que reintentar. [alAvanzar] se llama al terminar con cada ruta. */
    fun subir(email: String, parar: () -> Boolean = { false }, alAvanzar: () -> Unit = {}): Boolean {
        var quedan = false
        for (pendiente in almacen.de(email).filter { it.enMarcha }) {
            if (parar()) return true
            if (almacen.apartada(pendiente.clave)) continue // al soltarla se vuelve a llamar a la cola
            when (subirUna(pendiente)) {
                Respuesta.Reintentar -> quedan = true
                Respuesta.SinSesion -> return false
                else -> Unit
            }
            alAvanzar()
        }
        return quedan
    }

    /** Entre la lista y ahora puede haber cambiado, y puede volver a cambiar mientras se sube: solo se toca lo que hace la subida. */
    private fun subirUna(pendiente: RutaPendiente): Respuesta {
        val clave = pendiente.clave
        var actual = almacen.pendiente(clave) ?: return Respuesta.Bien()
        if (actual.eliminar) return eliminar(actual)
        val id = actual.idServidor ?: run {
            val ruta = almacen.ruta(clave)
            val respuesta = if (ruta == null) Respuesta.Rechazada else servidor.guardar(ruta)
            // La han borrado mientras se subía: si ha llegado a crearse, sobra
            if (almacen.pendiente(clave)?.eliminar == true) {
                if (respuesta == Respuesta.Reintentar || respuesta == Respuesta.SinSesion) return respuesta
                return eliminar(almacen.cambiar(clave) { it.copy(idServidor = (respuesta as? Respuesta.Bien)?.id) } ?: return respuesta)
            }
            if (respuesta !is Respuesta.Bien) {
                if (respuesta == Respuesta.Rechazada) almacen.cambiar(clave) { it.copy(rechazada = true) }
                return respuesta
            }
            // Ya tenía otro id: aquella se estaba eliminando, y esta es la misma creada otra vez
            actual = almacen.cambiar(clave) {
                val otra = it.idServidor != null && it.idServidor != respuesta.id
                it.copy(idServidor = respuesta.id, eliminar = it.eliminar || otra)
            } ?: return respuesta
            if (actual.eliminar) return eliminar(actual)
            respuesta.id
        }
        if (almacen.apartada(clave)) return Respuesta.Reintentar

        // Antes que las fotos, que pueden tardar y mientras tanto se estaría viendo
        if (actual.retirar) {
            when (val respuesta = servidor.dejarDePublicar(id)) {
                Respuesta.Reintentar, Respuesta.SinSesion -> return respuesta
                is Respuesta.Bien -> almacen.cambiar(clave) { it.copy(retirar = false) }
                else -> Unit // se resuelve en visibilidadAlDia
            }
        }
        return subirFotos(clave, id) ?: visibilidadAlDia(clave, id)
    }

    private fun eliminar(ficha: RutaPendiente): Respuesta {
        val respuesta = servidor.eliminar(ficha.clave, ficha.idServidor)
        if (respuesta != Respuesta.Reintentar && respuesta != Respuesta.SinSesion) almacen.borrar(ficha.clave)
        return respuesta
    }

    /** Null si no queda ninguna por subir. */
    private fun subirFotos(clave: String, id: Long): Respuesta? {
        if (almacen.fotos(clave).isEmpty()) return null
        // Si una foto llegó pero se perdió la respuesta, el servidor tiene una más de las apuntadas
        val enServidor = servidor.cuantasFotos(id) ?: return Respuesta.Reintentar
        val apuntadas = almacen.pendiente(clave)?.fotosSubidas ?: return null
        almacen.fotos(clave).take((enServidor - apuntadas).coerceAtLeast(0)).forEach { foto -> almacen.fotoSubida(clave, foto) }
        for (foto in almacen.fotos(clave)) {
            val respuesta = servidor.subirFoto(id, foto)
            if (respuesta == Respuesta.Reintentar || respuesta == Respuesta.SinSesion) return respuesta
            if (respuesta is Respuesta.Bien) almacen.fotoSubida(clave, foto) else foto.delete()
        }
        return null
    }

    /** Publica o retira según la ficha y la borra. Si cambia mientras contesta el servidor, otra vuelta con lo nuevo. */
    private fun visibilidadAlDia(clave: String, id: Long): Respuesta {
        while (true) {
            val quiere = almacen.pendiente(clave) ?: return Respuesta.Bien(id)
            val respuesta = when {
                quiere.retirar -> servidor.dejarDePublicar(id)
                quiere.publicar -> servidor.publicar(id, quiere.ensenarInclinacion)
                else -> Respuesta.Bien(id)
            }
            when (respuesta) {
                is Respuesta.Bien -> if (almacen.terminar(quiere)) return Respuesta.Bien(id)
                Respuesta.NoExiste -> {
                    almacen.borrar(clave)
                    return respuesta
                }
                Respuesta.Rechazada -> {
                    // Al retirar no se olvida: puede seguir publicada, y se prueba otra vez al abrir la app
                    if (quiere.retirar) return respuesta
                    val queda = almacen.cambiar(clave) { if (it.publicar) it.copy(noPublicada = true) else it }
                    if (queda == null || queda.noPublicada) return respuesta
                }
                Respuesta.Reintentar, Respuesta.SinSesion -> return respuesta
            }
        }
    }
}
