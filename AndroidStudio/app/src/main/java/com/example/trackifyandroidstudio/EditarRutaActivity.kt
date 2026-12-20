package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Nombre, moto y descripción de una ruta ya guardada. Devuelve la ruta actualizada en [EXTRA_RUTA]. */
class EditarRutaActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
        private const val CLAVE_MOTO = "moto"

        fun intent(context: Context, ruta: RutaResponse): Intent =
            Intent(context, EditarRutaActivity::class.java).putExtra(EXTRA_RUTA, ruta)
    }

    private lateinit var ruta: RutaResponse
    private lateinit var rootView: View
    private lateinit var tilNombre: TextInputLayout
    private lateinit var etNombre: TextInputEditText
    private lateinit var etDescripcion: TextInputEditText
    private lateinit var tilMoto: TextInputLayout
    private lateinit var acMoto: MaterialAutoCompleteTextView
    private lateinit var btnAnadirMoto: MaterialButton
    private lateinit var btnGuardar: MaterialButton

    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }
    /** 0 = sin moto, como en la API. */
    private var motoElegida = 0L
    private var guardando = false

    private val añadirMoto = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) cargarMotos(reciente = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recibida = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RUTA, RutaResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_RUTA) as? RutaResponse
        }
        if (recibida == null) {
            finish()
            return
        }
        ruta = recibida
        motoElegida = savedInstanceState?.getLong(CLAVE_MOTO) ?: ruta.motoId ?: 0L
        setContentView(R.layout.activity_editar_ruta)

        rootView = findViewById(R.id.rootEditarRuta)
        tilNombre = findViewById(R.id.tilNombreEditar)
        etNombre = findViewById(R.id.etNombreEditar)
        etDescripcion = findViewById(R.id.etDescripcionEditar)
        tilMoto = findViewById(R.id.tilMotoEditar)
        acMoto = findViewById(R.id.acMotoEditar)
        btnAnadirMoto = findViewById(R.id.btnAnadirMotoEditar)
        btnGuardar = findViewById(R.id.btnGuardar)

        prepararFormulario(::cerrar)
        if (savedInstanceState == null) {
            etNombre.setText(ruta.nombre)
            etDescripcion.setText(ruta.descripcion.orEmpty())
        }
        btnGuardar.setOnClickListener { guardar() }
        btnAnadirMoto.setOnClickListener { añadirMoto.launch(Intent(this, MotoFormActivity::class.java)) }
        cargarMotos()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(CLAVE_MOTO, motoElegida)
    }

    /** Sin red no sale el campo, y entonces la moto de la ruta no se toca. [reciente]: se elige la recién añadida. */
    private fun cargarMotos(reciente: Boolean = false) {
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                val motos = response.body()
                if (isFinishing || isDestroyed || !response.isSuccessful || motos == null) return
                SessionManager(this@EditarRutaActivity).guardarMotos(motos.map { it.id })
                if (reciente) motos.maxByOrNull { it.id }?.let { motoElegida = it.id }
                pintarMotos(motos)
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {}
        })
    }

    private fun pintarMotos(motos: List<MotoResponse>) {
        btnAnadirMoto.isVisible = motos.isEmpty()
        tilMoto.isVisible = motos.isNotEmpty()
        val opciones = listOf(0L to "Sin moto") + motos.map { it.id to it.nombre }
        acMoto.setSimpleItems(opciones.map { it.second }.toTypedArray())
        acMoto.setText((opciones.firstOrNull { it.first == motoElegida } ?: opciones.first()).second, false)
        acMoto.setOnItemClickListener { _, _, posicion, _ -> motoElegida = opciones[posicion].first }
    }

    private fun texto(campo: TextInputEditText) = campo.text?.toString()?.trim().orEmpty()

    private fun hayCambios() = texto(etNombre) != ruta.nombre ||
        texto(etDescripcion) != ruta.descripcion.orEmpty() || motoElegida != (ruta.motoId ?: 0L)

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun guardar() {
        val nombre = texto(etNombre)
        tilNombre.error = if (nombre.isEmpty()) "Ponle un nombre a la ruta" else null
        if (nombre.isEmpty() || guardando) return
        ocupar(true)
        // null = dejar la moto como está (no se han podido cargar)
        val moto = motoElegida.takeIf { tilMoto.isVisible }
        RetrofitClient.api.actualizarRuta(token, ruta.id, ActualizarRutaRequest(nombre, texto(etDescripcion), moto))
            .enqueue(object : Callback<RutaResponse> {
                override fun onResponse(call: Call<RutaResponse>, response: Response<RutaResponse>) {
                    if (isFinishing || isDestroyed) return
                    val guardada = response.body()
                    if (!response.isSuccessful || guardada == null) {
                        fallo("No se pudieron guardar los cambios")
                        return
                    }
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_RUTA, guardada))
                    finish()
                }

                override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    fallo("No se pudieron guardar los cambios. Revisa tu conexión.")
                }
            })
    }

    private fun fallo(texto: String) {
        ocupar(false)
        Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).setAnchorView(btnGuardar).show()
    }

    private fun ocupar(si: Boolean) {
        guardando = si
        btnGuardar.isEnabled = !si
        btnGuardar.text = if (si) "Guardando…" else "Guardar cambios"
    }
}
