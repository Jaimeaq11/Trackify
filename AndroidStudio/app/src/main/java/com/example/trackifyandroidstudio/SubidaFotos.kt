package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.concurrent.thread

/**
 * Prepara una imagen del móvil para subirla al servidor (Supabase Storage por detrás):
 * la reduce a un tamaño razonable y la comprime en JPEG para no pasar del límite de 5 MB
 * ni gastar datos de más. El trabajo pesado va en otro hilo y el resultado vuelve al principal.
 */
object SubidaFotos {

    private const val LADO_MAX_PX = 1600
    private const val CALIDAD_JPEG = 85
    private val principal = Handler(Looper.getMainLooper())

    /** Devuelve (en el hilo principal) la parte multipart "foto", o null si no se pudo leer la imagen. */
    fun preparar(context: Context, uri: Uri, alTerminar: (MultipartBody.Part?) -> Unit) {
        val appContext = context.applicationContext
        thread {
            val parte = try {
                val bytes = comprimir(appContext, uri)
                bytes?.let {
                    MultipartBody.Part.createFormData(
                        "foto",
                        "foto.jpg",
                        it.toRequestBody("image/jpeg".toMediaType())
                    )
                }
            } catch (_: Exception) {
                null
            }
            principal.post { alTerminar(parte) }
        }
    }

    /** La parte multipart de una ya comprimida. */
    fun parte(foto: File): MultipartBody.Part =
        MultipartBody.Part.createFormData("foto", "foto.jpg", foto.asRequestBody("image/jpeg".toMediaType()))

    /** El JPEG listo para subir, o null si no se pudo leer. Llamar en otro hilo. */
    fun comprimir(context: Context, uri: Uri): ByteArray? {
        val foto = leer(context, uri, LADO_MAX_PX) ?: return null
        return ByteArrayOutputStream().use { salida ->
            foto.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, salida)
            salida.toByteArray()
        }
    }

    /** Lee una imagen del móvil, del derecho y con el lado largo de [ladoMax] como mucho. Llamar en otro hilo. */
    fun leer(context: Context, uri: Uri, ladoMax: Int): Bitmap? {
        val resolver = context.contentResolver

        // 1. Solo medidas, para no cargar en memoria una foto de 50 MP entera
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }
        if (medidas.outWidth <= 0 || medidas.outHeight <= 0) return null

        var muestreo = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / (muestreo * 2) >= ladoMax) muestreo *= 2

        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestreo })
        } ?: return null

        // 2. Ajuste fino al lado máximo
        val escala = ladoMax.toFloat() / maxOf(bitmap.width, bitmap.height)
        val final = if (escala < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * escala).toInt(), (bitmap.height * escala).toInt(), true)
        } else {
            bitmap
        }

        // 3. La cámara guarda la foto tumbada y apunta el giro aparte; al recomprimirla ese dato se pierde
        val giro = resolver.openInputStream(uri)?.use { gradosDeGiro(it) } ?: 0
        return if (giro == 0) final else Bitmap.createBitmap(
            final, 0, 0, final.width, final.height, Matrix().apply { postRotate(giro.toFloat()) }, true
        )
    }

    private fun gradosDeGiro(foto: InputStream): Int =
        when (ExifInterface(foto).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
}
