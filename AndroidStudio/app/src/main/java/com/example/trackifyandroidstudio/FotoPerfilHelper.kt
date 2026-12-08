package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.ImageView
import coil.load
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import java.io.File

/**
 * Todo lo relacionado con elegir y recortar la foto de perfil, compartido
 * entre EditarPerfilActivity y OnboardingActivity.
 */
object FotoPerfilHelper {

    private const val PREFIJO = "avatar_"
    private const val TAMANIO_PX = 512

    /** Opciones del panel de recorte: abre la galería y luego el encuadre circular 1:1. */
    fun opcionesRecorte(): CropImageContractOptions = CropImageContractOptions(
        uri = null, // null = que la librería abra la galería primero
        cropImageOptions = CropImageOptions(
            imageSourceIncludeGallery = true,
            imageSourceIncludeCamera = false,
            cropShape = CropImageView.CropShape.OVAL,
            fixAspectRatio = true,
            aspectRatioX = 1,
            aspectRatioY = 1,
            guidelines = CropImageView.Guidelines.ON_TOUCH,
            multiTouchEnabled = true,
            autoZoomEnabled = true,
            maxZoom = 8,
            allowRotation = true,
            allowFlipping = false,
            outputCompressFormat = Bitmap.CompressFormat.JPEG,
            outputCompressQuality = 90,
            outputRequestWidth = TAMANIO_PX,
            outputRequestHeight = TAMANIO_PX,
            outputRequestSizeOptions = CropImageView.RequestSizeOptions.RESIZE_INSIDE,
            activityTitle = "Encuadra tu foto",
            cropMenuCropButtonTitle = "Usar foto"
        )
    )

    /**
     * Copia la foto recortada (que la librería deja en la caché) a almacenamiento interno
     * para que no se pierda. Devuelve la URI como String, o null si algo falla.
     * Usa un nombre distinto cada vez para que el ImageView no se quede con la foto anterior.
     */
    fun guardarRecorte(context: Context, recorte: Uri): String? {
        return try {
            val destino = File(context.filesDir, "$PREFIJO${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(recorte)?.use { entrada ->
                destino.outputStream().use { salida -> entrada.copyTo(salida) }
            } ?: return null
            borrarAntiguas(context, conservar = destino)
            Uri.fromFile(destino).toString()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Pinta la foto de perfil en el ImageView, sea una URL (foto de Google)
     * o un archivo local recortado. Si no se puede cargar, llama a onError.
     */
    fun cargarEn(imageView: ImageView, fotoUri: String, onError: () -> Unit = {}) {
        imageView.load(fotoUri) {
            crossfade(true)
            listener(onError = { _, _ -> onError() })
        }
    }

    /** Borra avatares viejos, salvo el nuevo y el que esté guardado en la sesión ahora mismo. */
    private fun borrarAntiguas(context: Context, conservar: File) {
        val actual = SessionManager(context).obtenerFotoUri()
        context.filesDir.listFiles { f -> f.name.startsWith(PREFIJO) }?.forEach { f ->
            if (f != conservar && Uri.fromFile(f).toString() != actual) f.delete()
        }
    }
}
