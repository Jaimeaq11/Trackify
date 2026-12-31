package com.example.trackifyandroidstudio

import com.google.gson.Gson
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Lo que hay que saber de una ruta sin subir para enseñarla; sus puntos van aparte, que pesan mucho más. */
data class RutaPendiente(
    val clave: String,
    /** De quién es: si entra otra cuenta en este móvil, ni la ve ni se sube a su nombre. */
    val email: String,
    val nombre: String,
    val fecha: String,
    val horaInicio: String,
    val distanciaKm: Double,
    /** La ruta ya está en el servidor y solo faltan fotos. */
    val idServidor: Long? = null,
    val fotosSubidas: Int = 0,
    /** El servidor no la acepta: no se reintenta, pero tampoco se borra sin que lo sepa. */
    val rechazada: Boolean = false,
    /** Lo elegido al guardarla. Una ficha de antes no lo trae, y entonces no se publica. */
    val publicar: Boolean = false,
    val ensenarInclinacion: Boolean = false,
    /** Ya está subida, pero el servidor no deja publicarla: no se reintenta y se avisa. */
    val noPublicada: Boolean = false,
    /** Ya no se quiere publicar, pero puede que llegara a publicarse: hay que decírselo al servidor. */
    val retirar: Boolean = false,
    /** Se ha borrado, pero una subida a medias pudo llegar al servidor: falta comprobarlo y eliminarla allí. */
    val eliminar: Boolean = false
) {
    /** Le queda algo por hacer sola; si no, solo sigue aquí para avisar. */
    val enMarcha: Boolean get() = !rechazada && !noPublicada

    /** Con otra elección. Vale también si ya se ha hecho en el servidor: repetirlo no cambia nada. */
    fun con(visibilidad: Visibilidad) = copy(
        publicar = visibilidad.publicar,
        ensenarInclinacion = visibilidad.ensenarInclinacion,
        noPublicada = false,
        retirar = !visibilidad.publicar && idServidor != null
    )
}

/**
 * La misma ruta da siempre la misma clave, aunque se cierre la app a mitad de la subida. Si se sigue grabando
 * cambia: ya no es la ruta que pudo llegar al servidor.
 */
fun claveDeSubida(email: String, inicioMs: Long, finMs: Long, puntos: Int): String =
    UUID.nameUUIDFromBytes("${email.lowercase()}|$inicioMs|$finMs|$puntos".toByteArray()).toString()

/**
 * Rutas guardadas en el móvil a la espera de internet. Cada una son tres tipos de archivo: `clave.json` (la
 * ficha), `clave.ruta` (la ruta entera) y `clave_0.jpg`… La ficha se escribe la última: sin ella, la ruta no existe.
 */
class AlmacenRutas(private val carpeta: File) {

    private val gson = Gson()

    private fun ficha(clave: String) = File(carpeta, "$clave.json")
    private fun cuerpo(clave: String) = File(carpeta, "$clave.ruta")

    /** Las fotos, antes de llamar a [guardar]. */
    fun guardarFoto(clave: String, numero: Int, jpeg: ByteArray) {
        carpeta.mkdirs()
        escribir(File(carpeta, "${clave}_$numero.jpg"), jpeg)
    }

    /** Lanza una excepción si no se pudo escribir (sin espacio): entonces la ruta no se da por guardada. */
    fun guardar(
        ruta: NuevaRutaRequest,
        email: String,
        visibilidad: Visibilidad? = null
    ) {
        carpeta.mkdirs()
        escribir(cuerpo(requireNotNull(ruta.claveSubida)), gson.toJson(ruta))
        escribirFicha(ruta, email, null, visibilidad)
    }

    /** Lo mismo con una que ya está en el servidor: solo la ficha, para lo que le falte. */
    fun apuntar(ruta: NuevaRutaRequest, email: String, idServidor: Long, visibilidad: Visibilidad) {
        carpeta.mkdirs()
        escribirFicha(ruta, email, idServidor, visibilidad)
    }

    private fun escribirFicha(ruta: NuevaRutaRequest, email: String, idServidor: Long?, visibilidad: Visibilidad?) {
        val clave = requireNotNull(ruta.claveSubida)
        escribir(
            ficha(clave),
            gson.toJson(
                RutaPendiente(
                    clave, email.lowercase(), ruta.nombre, ruta.fecha, ruta.horaInicio, ruta.distanciaKm, idServidor,
                    publicar = visibilidad?.publicar == true,
                    ensenarInclinacion = visibilidad?.ensenarInclinacion == true
                )
            )
        )
    }

    // ---------- Apartar: mientras una pantalla trabaja con una ruta, la cola no la toca ----------

    /** Solo en memoria: si Android mata la app, deja de estar apartada y la cola sigue con ella. */
    fun apartar(clave: String) {
        apartadas += clave
    }

    fun soltar(clave: String) {
        apartadas -= clave
    }

    fun apartada(clave: String) = clave in apartadas

    /**
     * Cambia la ficha a partir de como está ahora, no de una copia de antes: la pantalla y la subida la tocan a la vez.
     * Devuelve cómo queda, o null si ya no está.
     */
    fun cambiar(clave: String, cambio: (RutaPendiente) -> RutaPendiente): RutaPendiente? = synchronized(cerrojo) {
        val nueva = cambio(leer(ficha(clave)) ?: return null)
        escribir(ficha(clave), gson.toJson(nueva))
        nueva
    }

    /** Lo mismo con una que ya está en el servidor (ver [subida]). Si la ficha no tenía el id, se le apunta. */
    fun cambiarSubida(idServidor: Long, clave: String?, cambio: (RutaPendiente) -> RutaPendiente): RutaPendiente? =
        synchronized(cerrojo) {
            cambiar(subida(idServidor, clave)?.clave ?: return null) { cambio(it.copy(idServidor = idServidor)) }
        }

    /**
     * La ficha de una que ya está en el servidor; null si no le queda nada pendiente. Si se perdió la respuesta al
     * subirla, la ficha no sabe su id y se reconoce por la [clave] (null con un servidor antiguo, que no la manda).
     */
    fun subida(idServidor: Long, clave: String?): RutaPendiente? =
        todas().find { !it.eliminar && (it.idServidor == idServidor || (it.idServidor == null && it.clave == clave)) }

    /**
     * Se ha eliminado la ruta en el servidor. True si la cola aún tiene que comprobar algo: puede haber una subida en
     * marcha que la vuelva a crear, con otro id. Sin [clave] (servidor antiguo) no se podría buscar.
     */
    fun borrarSubida(idServidor: Long, clave: String?): Boolean = synchronized(cerrojo) {
        val ficha = todas().find { it.idServidor == idServidor || it.clave == clave } ?: return false
        if (clave == null) {
            borrar(ficha.clave)
            return false
        }
        marcarEliminada(ficha.copy(idServidor = ficha.idServidor.takeIf { it != idServidor }))
        true
    }

    /** Lo que pesa se borra antes, y así queda sitio para apuntarlo. */
    private fun marcarEliminada(ficha: RutaPendiente) {
        cuerpo(ficha.clave).delete()
        borrarFotos(ficha.clave)
        val borrada = ficha.copy(publicar = false, retirar = false, rechazada = false, noPublicada = false, eliminar = true)
        try {
            escribir(ficha(ficha.clave), gson.toJson(borrada))
        } catch (_: IOException) {
            ficha(ficha.clave).delete() // sin ella, al menos no se sube ni se publica
        }
    }

    /** Ha salido de la comunidad: lo que esperaba se sube igual, pero no se publica aunque vuelva a entrar. */
    fun noPublicarNinguna(email: String) = de(email).filter { it.publicar }.forEach { pendiente ->
        cambiar(pendiente.clave) { it.con(Visibilidad(false, it.ensenarInclinacion)) }
    }

    /** Que no se publique una ya subida. Si acaba de publicarse y su ficha ya no está, se vuelve a crear para retirarla. */
    fun noPublicar(pendiente: RutaPendiente) = synchronized(cerrojo) {
        val ahora = leer(ficha(pendiente.clave)) ?: pendiente
        escribir(ficha(pendiente.clave), gson.toJson(ahora.con(Visibilidad(false, ahora.ensenarInclinacion))))
    }

    /** Borra la ficha solo si sigue como [hecha]; si no, ha cambiado mientras tanto y queda algo por hacer. */
    fun terminar(hecha: RutaPendiente): Boolean = synchronized(cerrojo) {
        val ahora = leer(ficha(hecha.clave))
        if (ahora != null && ahora != hecha) return false
        borrar(hecha.clave)
        true
    }

    /**
     * Borra una que solo está en el móvil. False si ya se ha subido: entonces se queda, pero sin publicar.
     * Si pudo llegar al servidor sin que se sepa, la cola lo comprueba y la elimina.
     */
    fun borrarSinSubir(clave: String): Boolean = synchronized(cerrojo) {
        val ahora = leer(ficha(clave))
        if (ahora == null || ahora.eliminar) return false
        if (ahora.idServidor != null) {
            if (ahora.publicar) escribir(ficha(clave), gson.toJson(ahora.con(Visibilidad(false, ahora.ensenarInclinacion))))
            return false
        }
        if (ahora.rechazada) borrar(clave) else marcarEliminada(ahora)
        true
    }

    private fun todas(): List<RutaPendiente> =
        carpeta.listFiles { f -> f.extension == "json" }.orEmpty().mapNotNull(::leer)

    /** Las de esa cuenta, la más antigua primero. */
    fun de(email: String): List<RutaPendiente> =
        todas().filter { it.email == email.lowercase() }.sortedWith(compareBy({ it.fecha }, { it.horaInicio }))

    /** Las que se enseñan: retirar o eliminar una se hace por detrás, y las apartadas las lleva otra pantalla. */
    fun visibles(email: String): List<RutaPendiente> = de(email).filter { !it.retirar && !it.eliminar && !apartada(it.clave) }

    /** Como está ahora en el móvil; null si ya no está. */
    fun pendiente(clave: String): RutaPendiente? = leer(ficha(clave))

    private fun leer(ficha: File): RutaPendiente? =
        runCatching { gson.fromJson(ficha.readText(), RutaPendiente::class.java) }.getOrNull()

    fun ruta(clave: String): NuevaRutaRequest? =
        runCatching { gson.fromJson(cuerpo(clave).readText(), NuevaRutaRequest::class.java) }.getOrNull()

    fun fotos(clave: String): List<File> =
        carpeta.listFiles { f -> f.name.startsWith("${clave}_") && f.extension == "jpg" }.orEmpty().sortedBy { it.name }

    fun borrar(clave: String) = synchronized(cerrojo) {
        ficha(clave).delete()
        cuerpo(clave).delete()
        borrarFotos(clave)
    }

    /** También las que se quedaron a medio escribir. */
    fun borrarFotos(clave: String) = carpeta.listFiles { f -> f.name.startsWith("${clave}_") }.orEmpty().forEach { it.delete() }

    /** Ya está en el servidor. Se cuenta antes de borrarla: si no se puede, la cola ve que sobra una y es justo esta. */
    fun fotoSubida(clave: String, foto: File) {
        cambiar(clave) { it.copy(fotosSubidas = it.fotosSubidas + 1) }
        foto.delete()
    }

    private companion object {
        /** Se cambia desde la pantalla mientras otro hilo sube: sin turno, una ficha borrada o cambiada podría volver y publicarse. */
        val cerrojo = Any()
        val apartadas: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }

    private fun escribir(destino: File, texto: String) = escribir(destino, texto.toByteArray())

    /** Si la app se cierra a mitad de escribir, queda la versión anterior y no una rota. */
    private fun escribir(destino: File, contenido: ByteArray) {
        val temporal = File(destino.path + ".tmp")
        temporal.writeBytes(contenido)
        Files.move(temporal.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

/** "1 ruta sin subir" y qué va a pasar con ella; null si no hay nada pendiente. */
fun textoPendientes(rutas: List<RutaPendiente>): Pair<String, String>? {
    val (enteras, yaSubidas) = rutas.filter { it.enMarcha }.partition { it.idServidor == null }
    val porPublicar = yaSubidas.count { it.publicar }
    val rechazadas = rutas.count { it.rechazada }
    val todasSePublican = enteras.all { it.publicar }
    return when {
        rutas.isEmpty() -> null
        enteras.size == 1 ->
            "1 ruta sin subir" to if (todasSePublican) "Se subirá y se publicará sola con internet" else "Se subirá sola con internet"
        enteras.isNotEmpty() ->
            "${enteras.size} rutas sin subir" to
                if (todasSePublican) "Se subirán y se publicarán solas con internet" else "Se subirán solas con internet"
        porPublicar == 1 -> "1 ruta sin publicar" to "Se publicará sola con internet"
        porPublicar > 1 -> "$porPublicar rutas sin publicar" to "Se publicarán solas con internet"
        yaSubidas.isNotEmpty() -> "Fotos sin subir" to "Se subirán solas con internet"
        rechazadas == 1 -> "1 ruta no se ha podido subir" to "Toca para verlo"
        rechazadas > 1 -> "$rechazadas rutas no se han podido subir" to "Toca para verlo"
        rutas.size == 1 -> "1 ruta no se ha publicado" to "Toca para verlo"
        else -> "${rutas.size} rutas no se han publicado" to "Toca para verlo"
    }
}
