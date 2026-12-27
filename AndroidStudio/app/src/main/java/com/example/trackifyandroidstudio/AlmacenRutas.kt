package com.example.trackifyandroidstudio

import com.google.gson.Gson
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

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
    val rechazada: Boolean = false
)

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

    /** Dónde dejar una foto antes de llamar a [guardar]. */
    fun ficheroFoto(clave: String, numero: Int): File {
        carpeta.mkdirs()
        return File(carpeta, "${clave}_$numero.jpg")
    }

    /** Lanza una excepción si no se pudo escribir (sin espacio): entonces la ruta no se da por guardada. */
    fun guardar(ruta: NuevaRutaRequest, email: String, idServidor: Long? = null, fotosSubidas: Int = 0) {
        val clave = requireNotNull(ruta.claveSubida)
        carpeta.mkdirs()
        escribir(cuerpo(clave), gson.toJson(ruta))
        escribir(
            ficha(clave),
            gson.toJson(
                RutaPendiente(
                    clave, email.lowercase(), ruta.nombre, ruta.fecha, ruta.horaInicio, ruta.distanciaKm, idServidor, fotosSubidas
                )
            )
        )
    }

    /** No hace nada si mientras tanto se ha borrado. */
    fun actualizar(pendiente: RutaPendiente) {
        val ficha = ficha(pendiente.clave)
        if (ficha.exists()) escribir(ficha, gson.toJson(pendiente))
    }

    /** Las de esa cuenta, la más antigua primero. */
    fun de(email: String): List<RutaPendiente> =
        carpeta.listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { f -> runCatching { gson.fromJson(f.readText(), RutaPendiente::class.java) }.getOrNull() }
            .filter { it.email == email.lowercase() }
            .sortedWith(compareBy({ it.fecha }, { it.horaInicio }))

    fun ruta(clave: String): NuevaRutaRequest? =
        runCatching { gson.fromJson(cuerpo(clave).readText(), NuevaRutaRequest::class.java) }.getOrNull()

    fun fotos(clave: String): List<File> =
        carpeta.listFiles { f -> f.name.startsWith("${clave}_") && f.extension == "jpg" }.orEmpty().sortedBy { it.name }

    fun borrar(clave: String) {
        ficha(clave).delete()
        cuerpo(clave).delete()
        fotos(clave).forEach { it.delete() }
    }

    /** Si la app se cierra a mitad de escribir, queda la versión anterior y no una rota. */
    private fun escribir(destino: File, texto: String) {
        val temporal = File(destino.path + ".tmp")
        temporal.writeText(texto)
        Files.move(temporal.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

/** "1 ruta sin subir" y qué va a pasar con ella; null si no hay nada pendiente. */
fun textoPendientes(rutas: List<RutaPendiente>): Pair<String, String>? {
    val porSubir = rutas.filter { !it.rechazada }
    val enteras = porSubir.count { it.idServidor == null }
    return when {
        rutas.isEmpty() -> null
        porSubir.isEmpty() ->
            (if (rutas.size == 1) "1 ruta no se ha podido subir" else "${rutas.size} rutas no se han podido subir") to "Toca para verlo"
        enteras == 0 -> "Fotos sin subir" to "Se subirán solas con internet"
        enteras == 1 -> "1 ruta sin subir" to "Se subirá sola con internet"
        else -> "$enteras rutas sin subir" to "Se subirán solas con internet"
    }
}
