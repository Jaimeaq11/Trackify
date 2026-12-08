package com.example.trackifyandroidstudio

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale

class RutaDetalleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
    }

    private lateinit var ruta: RutaResponse
    private lateinit var progressDetalle: LinearProgressIndicator
    private lateinit var tvNombre: TextView
    private lateinit var tvFecha: TextView
    private lateinit var tvHorario: TextView
    private lateinit var tvDescripcion: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvDuracion: TextView
    private lateinit var btnEditar: MaterialButton
    private lateinit var btnBorrar: MaterialButton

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

        val topAppBar = findViewById<MaterialToolbar>(R.id.topAppBarDetalle)
        topAppBar.setNavigationOnClickListener { finish() }

        progressDetalle = findViewById(R.id.progressDetalle)
        tvNombre = findViewById(R.id.tvDetalleNombre)
        tvFecha = findViewById(R.id.tvDetalleFecha)
        tvHorario = findViewById(R.id.tvDetalleHorario)
        tvDescripcion = findViewById(R.id.tvDetalleDescripcion)
        tvInclinacion = findViewById(R.id.tvDetalleInclinacion)
        tvVelocidad = findViewById(R.id.tvDetalleVelocidad)
        tvDistancia = findViewById(R.id.tvDetalleDistancia)
        tvDuracion = findViewById(R.id.tvDetalleDuracion)
        btnEditar = findViewById(R.id.btnEditarRuta)
        btnBorrar = findViewById(R.id.btnBorrarRuta)

        mostrarDatosRuta()

        btnEditar.setOnClickListener { mostrarDialogoEditar() }
        btnBorrar.setOnClickListener { mostrarDialogoBorrar() }
    }

    private fun mostrarDatosRuta() {
        tvNombre.text = ruta.nombre
        tvFecha.text = ruta.fecha

        val inicio = ruta.horaInicio?.takeIf { it.isNotBlank() }
        val fin = ruta.horaFin?.takeIf { it.isNotBlank() }
        tvHorario.text = when {
            inicio != null && fin != null -> "$inicio – $fin"
            inicio != null -> "Inicio: $inicio"
            else -> "Horario no registrado"
        }

        if (ruta.descripcion.isNullOrBlank()) {
            tvDescripcion.text = "Sin descripción"
            tvDescripcion.alpha = 0.65f
        } else {
            tvDescripcion.text = ruta.descripcion
            tvDescripcion.alpha = 1.0f
        }

        tvInclinacion.text = "${ruta.inclinacionMaxima}°"
        tvVelocidad.text = "${ruta.velocidadMaxima} km/h"
        tvDistancia.text = "${ruta.distanciaKm} km"

        val mins = ruta.duracionSegundos / 60
        val secs = ruta.duracionSegundos % 60
        tvDuracion.text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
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
            hint = "Descripción"
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = lp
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
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val nuevoNombre = etNombre.text?.toString()?.trim().orEmpty()
                val nuevaDesc = etDescripcion.text?.toString()?.trim().orEmpty()
                if (nuevoNombre.isEmpty()) {
                    tilNombre.error = "El nombre no puede estar vacío"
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
                if (response.isSuccessful && response.body() != null) {
                    ruta = response.body()!!
                    mostrarDatosRuta()
                    setResult(Activity.RESULT_OK)
                    Toast.makeText(this@RutaDetalleActivity, "Ruta actualizada", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        this@RutaDetalleActivity,
                        "No se pudo actualizar (${response.code()})",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                setCargando(false)
                Toast.makeText(
                    this@RutaDetalleActivity,
                    "Error de conexión: ${t.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    private fun mostrarDialogoBorrar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Borrar ruta")
            .setMessage("¿Seguro que quieres borrar \"${ruta.nombre}\"? Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar") { _, _ ->
                borrarRutaEnServidor()
            }
            .show()
    }

    private fun borrarRutaEnServidor() {
        val token = SessionManager(this).obtenerToken() ?: ""
        setCargando(true)

        RetrofitClient.api.eliminarRuta("Bearer $token", ruta.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                setCargando(false)
                if (response.isSuccessful) {
                    setResult(Activity.RESULT_OK)
                    Toast.makeText(this@RutaDetalleActivity, "Ruta eliminada", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(
                        this@RutaDetalleActivity,
                        "No se pudo borrar (${response.code()})",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                setCargando(false)
                Toast.makeText(
                    this@RutaDetalleActivity,
                    "Error de conexión: ${t.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    private fun setCargando(cargando: Boolean) {
        progressDetalle.visibility = if (cargando) View.VISIBLE else View.GONE
        btnEditar.isEnabled = !cargando
        btnBorrar.isEnabled = !cargando
    }
}
