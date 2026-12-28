package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Crea el archivo de la ruta y abre el menú de compartir de Android. */
object CompartirRuta {

    private const val CARPETA = "compartir" // la misma que en xml/archivos_compartidos.xml

    /** [alFallar] se llama si no se puede crear el archivo (p. ej. sin espacio). */
    fun imagen(activity: Activity, ruta: RutaResponse, imagen: Bitmap, sinFondo: Boolean, alFallar: () -> Unit) =
        compartir(activity, nombreImagen(ruta, sinFondo), "image/png", "Compartir imagen", alFallar) { archivo ->
            archivo.outputStream().use { if (!imagen.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException() }
        }

    /** Antes de Android 10 haría falta pedir permiso para tocar la galería: ahí solo se puede compartir. */
    val sePuedeGuardar = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Deja la imagen en la galería, en la carpeta Trackify. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun guardarEnGaleria(activity: Activity, ruta: RutaResponse, imagen: Bitmap, sinFondo: Boolean, alAcabar: (Boolean) -> Unit) {
        val galeria = activity.applicationContext.contentResolver
        Thread {
            var uri: Uri? = null
            val guardada = try {
                uri = galeria.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, nombreImagen(ruta, sinFondo))
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Trackify")
                }) ?: throw IOException()
                val salida = galeria.openOutputStream(uri) ?: throw IOException()
                salida.use { if (!imagen.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException() }
                true
            } catch (_: Exception) { // sin espacio, o la galería del móvil no lo admite
                uri?.let { runCatching { galeria.delete(it, null, null) } }
                false
            }
            activity.runOnUiThread { if (!activity.isFinishing && !activity.isDestroyed) alAcabar(guardada) }
        }.start()
    }

    private fun nombreImagen(ruta: RutaResponse, sinFondo: Boolean) =
        nombreArchivo(ruta.nombre, ruta.fecha) + (if (sinFondo) "-sin-fondo" else "") + ".png"

    fun gpx(activity: Activity, ruta: RutaResponse, puntos: List<PuntoResponse>, alFallar: () -> Unit) =
        compartir(activity, nombreArchivo(ruta.nombre, ruta.fecha) + ".gpx", "application/gpx+xml", "Exportar GPX", alFallar) {
            it.writeText(gpxDe(ruta.nombre, ruta.fecha, puntos))
        }

    private fun compartir(
        activity: Activity, nombre: String, tipo: String, titulo: String, alFallar: () -> Unit, escribir: (File) -> Unit
    ) {
        Thread {
            val archivo = try {
                val carpeta = File(activity.cacheDir, CARPETA).apply { mkdirs() }
                // Los de hoy se quedan: la otra app puede estar enviándolos todavía
                val ayer = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
                carpeta.listFiles()?.filter { it.lastModified() < ayer }?.forEach { it.delete() }
                File(carpeta, nombre).also(escribir)
            } catch (_: IOException) {
                null
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (archivo == null) {
                    alFallar()
                    return@runOnUiThread
                }
                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.archivos", archivo)
                ShareCompat.IntentBuilder(activity).setType(tipo).setStream(uri).setChooserTitle(titulo).startChooser()
            }
        }.start()
    }
}
