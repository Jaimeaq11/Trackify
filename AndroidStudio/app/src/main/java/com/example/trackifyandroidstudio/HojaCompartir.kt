package com.example.trackifyandroidstudio

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import androidx.core.graphics.createBitmap
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup

/** Cómo va a quedar la imagen de la ruta, con fondo o sin él, antes de compartirla o guardarla. */
class HojaCompartir(
    private val activity: Activity,
    private val ruta: RutaResponse,
    private val puntos: List<PuntoResponse>,
    private val alFallar: () -> Unit,
    private val alGuardar: () -> Unit
) {
    private val hoja = BottomSheetDialog(activity)
    private val vista = LayoutInflater.from(activity).inflate(R.layout.hoja_compartir, null)
    private val vistaPrevia: ImageView = vista.findViewById(R.id.ivVistaPrevia)
    private val btnGuardar: MaterialButton = vista.findViewById(R.id.btnGuardarImagen)
    private val btnCompartir: MaterialButton = vista.findViewById(R.id.btnCompartirImagen)

    private val sinFondo by lazy { ImagenRuta.crearSinFondo(activity, ruta, puntos) }
    private val conFondo by lazy { ImagenRuta.crear(activity, ruta, puntos) }
    private var eligeSinFondo = true
    private val elegida get() = if (eligeSinFondo) sinFondo else conFondo

    fun abrir() {
        vistaPrevia.background = cuadritos()
        vista.findViewById<MaterialButtonToggleGroup>(R.id.selectorFondo).addOnButtonCheckedListener { _, id, marcado ->
            if (marcado) {
                eligeSinFondo = id == R.id.btnSinFondo
                pintar()
            }
        }
        btnGuardar.isVisible = CompartirRuta.sePuedeGuardar
        btnGuardar.setOnClickListener { guardar() }
        btnCompartir.setOnClickListener { compartir() }
        pintar()
        hoja.setContentView(vista)
        hoja.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        hoja.behavior.skipCollapsed = true
        hoja.show()
    }

    private fun pintar() {
        vistaPrevia.setImageBitmap(elegida)
    }

    private fun compartir() {
        hoja.dismiss()
        CompartirRuta.imagen(activity, ruta, elegida, eligeSinFondo, alFallar)
    }

    private fun guardar() {
        if (!CompartirRuta.sePuedeGuardar) return
        btnGuardar.isEnabled = false
        btnCompartir.isEnabled = false
        CompartirRuta.guardarEnGaleria(activity, ruta, elegida, eligeSinFondo) { guardada ->
            hoja.dismiss()
            if (guardada) alGuardar() else alFallar()
        }
    }

    /** El fondo de cuadros con el que se enseña que algo es transparente. Oscuro siempre: los datos van en blanco. */
    private fun cuadritos(): BitmapDrawable {
        val lado = (10 * activity.resources.displayMetrics.density).toInt()
        val azulejo = createBitmap(lado * 2, lado * 2, Bitmap.Config.ARGB_8888)
        for (x in 0 until lado * 2) for (y in 0 until lado * 2) {
            azulejo.setPixel(x, y, if ((x < lado) == (y < lado)) 0xFF3A3D40.toInt() else 0xFF2C2F31.toInt())
        }
        return BitmapDrawable(activity.resources, azulejo).apply { setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }
}
