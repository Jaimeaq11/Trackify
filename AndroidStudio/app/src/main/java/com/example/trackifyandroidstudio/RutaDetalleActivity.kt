package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class RutaDetalleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
        /** Mensaje que el historial muestra en un Snackbar al volver (p. ej. "Ruta eliminada"). */
        const val EXTRA_MENSAJE = "extra_mensaje"
    }

    private lateinit var ruta: RutaResponse
    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progressDetalle: LinearProgressIndicator
    private lateinit var tvNombre: TextView
    private lateinit var tvFecha: TextView
    private lateinit var tvHorario: TextView
    private lateinit var tvDescripcion: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvDuracion: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ruta_detalle)

        val rutaRecibida = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RUTA, RutaResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_RUTA) as? RutaResponse
        }

        if (rutaRecibida == null) {
            finish()
            return
        }
        ruta = rutaRecibida

        rootView = findViewById(R.id.rootRutaDetalle)
        val appBar = findViewById<AppBarLayout>(R.id.appBarDetalle)
        val scrollDetalle = findViewById<View>(R.id.scrollDetalle)
        ViewCompat.setOnApplyWindowInsetsListener(appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scrollDetalle) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
            insets
        }

        topAppBar = findViewById(R.id.topAppBarDetalle)
        topAppBar.setNavigationOnClickListener { finish() }
        // Acciones secundarias en el menú ⋮ de la toolbar
        topAppBar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.accion_editar_ruta -> { mostrarDialogoEditar(); true }
                R.id.accion_eliminar_ruta -> { mostrarDialogoBorrar(); true }
                else -> false
            }
        }

        progressDetalle = findViewById(R.id.progressDetalle)
        tvNombre = findViewById(R.id.tvDetalleNombre)
        tvFecha = findViewById(R.id.tvDetalleFecha)
        tvHorario = findViewById(R.id.tvDetalleHorario)
        tvDescripcion = findViewById(R.id.tvDetalleDescripcion)
        tvInclinacion = findViewById(R.id.tvDetalleInclinacion)
        tvVelocidad = findViewById(R.id.tvDetalleVelocidad)
        tvDistancia = findViewById(R.id.tvDetalleDistancia)
        tvDuracion = findViewById(R.id.tvDetalleDuracion)

        mostrarDatosRuta()
    }

    private fun mostrarDatosRuta() {
        tvNombre.text = ruta.nombre
        tvFecha.text = Formato.fecha(ruta.fecha)

        val inicio = ruta.horaInicio?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        val fin = ruta.horaFin?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        tvHorario.text = when {
            inicio != null && fin != null -> "$inicio – $fin"
            inicio != null -> "Inicio: $inicio"
            else -> ""
        }
        tvHorario.visibility = if (tvHorario.text.isEmpty()) View.GONE else View.VISIBLE

        if (ruta.descripcion.isNullOrBlank()) {
            tvDescripcion.text = "Sin descripción"
            tvDescripcion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
        } else {
            tvDescripcion.text = ruta.descripcion
            tvDescripcion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface))
        }

        tvInclinacion.text = Formato.inclinacion(ruta.inclinacionMaxima)
        tvVelocidad.text = Formato.velocidad(ruta.velocidadMaxima)
        tvDistancia.text = Formato.distancia(ruta.distanciaKm)
        tvDuracion.text = Formato.duracion(ruta.duracionSegundos)
    }

    private fun mostrarDialogoEditar() {
        val paddingPx = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(paddingPx, paddingPx / 2, paddingPx, 0)
        }

        val tilNombre = TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            hint = "Nombre de la ruta"
        }
        val etNombre = TextInputEditText(tilNombre.context).apply {
            setText(ruta.nombre)
        }
        tilNombre.addView(etNombre)

        val tilDescripcion = TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            hint = "Notas (opcional)"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * resources.displayMetrics.density).toInt()
            }
        }
        val etDescripcion = TextInputEditText(tilDescripcion.context).apply {
            setText(ruta.descripcion ?: "")
            minLines = 2
        }
        tilDescripcion.addView(etDescripcion)

        container.addView(tilNombre)
        container.addView(tilDescripcion)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Editar ruta")
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val nuevoNombre = etNombre.text?.toString()?.trim().orEmpty()
                val nuevaDesc = etDescripcion.text?.toString()?.trim().orEmpty()
                if (nuevoNombre.isEmpty()) {
                    tilNombre.error = "Ponle un nombre a la ruta"
                    return@setOnClickListener
                }
                tilNombre.error = null
                dialog.dismiss()
                actualizarRutaEnServidor(nuevoNombre, nuevaDesc)
            }
        }
        dialog.show()
    }

    private fun actualizarRutaEnServidor(nuevoNombre: String, nuevaDescripcion: String) {
        val token = SessionManager(this).obtenerToken() ?: ""
        setCargando(true)

        RetrofitClient.api.actualizarRuta(
            "Bearer $token",
            ruta.id,
            ActualizarRutaRequest(nuevoNombre, nuevaDescripcion)
        ).enqueue(object : Callback<RutaResponse> {
            override fun onResponse(call: Call<RutaResponse>, response: Response<RutaResponse>) {
                setCargando(false)
                val rutaActualizada = response.body()
                if (response.isSuccessful && rutaActualizada != null) {
                    ruta = rutaActualizada
                    mostrarDatosRuta()
                    setResult(Activity.RESULT_OK)
                    Snackbar.make(rootView, "Ruta actualizada", Snackbar.LENGTH_SHORT).show()
                } else {
                    errorDeRed("No se pudieron guardar los cambios") {
                        actualizarRutaEnServidor(nuevoNombre, nuevaDescripcion)
                    }
                }
            }

            override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                setCargando(false)
                errorDeRed("No se pudieron guardar los cambios. Revisa tu conexión.") {
                    actualizarRutaEnServidor(nuevoNombre, nuevaDescripcion)
                }
            }
        })
    }

    private fun mostrarDialogoBorrar() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar esta ruta?")
            .setMessage("Se borrará «${ruta.nombre}» con todos sus datos. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ ->
                borrarRutaEnServidor()
            }
            .create()
        dialog.setOnShowListener {
            // Acción destructiva en color de error
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(this, R.color.md_theme_error))
        }
        dialog.show()
    }

    private fun borrarRutaEnServidor() {
        val token = SessionManager(this).obtenerToken() ?: ""
        setCargando(true)

        RetrofitClient.api.eliminarRuta("Bearer $token", ruta.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                setCargando(false)
                if (response.isSuccessful) {
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, "Ruta eliminada"))
                    finish()
                } else {
                    errorDeRed("No se pudo eliminar la ruta") { borrarRutaEnServidor() }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                setCargando(false)
                errorDeRed("No se pudo eliminar la ruta. Revisa tu conexión.") { borrarRutaEnServidor() }
            }
        })
    }

    private fun errorDeRed(mensaje: String, reintentar: () -> Unit) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { reintentar() }
            .show()
    }

    private fun setCargando(cargando: Boolean) {
        progressDetalle.visibility = if (cargando) View.VISIBLE else View.GONE
        topAppBar.menu.setGroupEnabled(0, !cargando)
    }
}
