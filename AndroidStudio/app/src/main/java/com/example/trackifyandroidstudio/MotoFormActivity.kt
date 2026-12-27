package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Calendar

/** Crear o editar una moto a pantalla completa (✕ arriba, Guardar abajo). */
class MotoFormActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_MOTO = "extra_moto"

        fun intentEditar(context: Context, moto: MotoResponse): Intent =
            Intent(context, MotoFormActivity::class.java).putExtra(EXTRA_MOTO, moto)
    }

    private var motoOriginal: MotoResponse? = null
    private var fotoNueva: Uri? = null
    private var guardando = false

    private lateinit var rootView: View
    private lateinit var btnGuardar: MaterialButton
    private lateinit var ivFoto: ImageView
    private lateinit var layoutFotoVacia: View
    private lateinit var tilMarca: TextInputLayout
    private lateinit var tilModelo: TextInputLayout
    private lateinit var tilAnio: TextInputLayout
    private lateinit var tilCilindrada: TextInputLayout
    private lateinit var tilPotencia: TextInputLayout
    private lateinit var camposMoto: CamposMoto
    private lateinit var etApodo: TextInputEditText
    private lateinit var etAnio: TextInputEditText
    private lateinit var etCilindrada: TextInputEditText
    private lateinit var etPotencia: TextInputEditText
    private lateinit var etColor: TextInputEditText
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }

    private val elegirFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            fotoNueva = uri
            ivFoto.visibility = View.VISIBLE
            layoutFotoVacia.visibility = View.GONE
            ivFoto.load(uri) { crossfade(true) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SessionManager(this).obtenerToken() == null) { // desde la notificación, tras cerrar sesión
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_moto_form)

        motoOriginal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_MOTO, MotoResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_MOTO) as? MotoResponse
        }

        rootView = findViewById(R.id.rootMotoForm)
        prepararFormulario(::cerrar)
        findViewById<TextView>(R.id.tvTituloMotoForm).text = if (motoOriginal == null) "Añadir moto" else "Editar moto"
        btnGuardar = findViewById(R.id.btnGuardar)
        btnGuardar.setOnClickListener { guardar() }

        ivFoto = findViewById(R.id.ivFotoMotoForm)
        layoutFotoVacia = findViewById(R.id.layoutFotoMotoVacia)
        tilMarca = findViewById(R.id.tilMarca)
        tilModelo = findViewById(R.id.tilModelo)
        tilAnio = findViewById(R.id.tilAnio)
        tilCilindrada = findViewById(R.id.tilCilindrada)
        tilPotencia = findViewById(R.id.tilPotencia)
        camposMoto = CamposMoto(findViewById(R.id.etMarca), findViewById(R.id.etModelo))
        etApodo = findViewById(R.id.etApodo)
        etAnio = findViewById(R.id.etAnio)
        etCilindrada = findViewById(R.id.etCilindrada)
        etPotencia = findViewById(R.id.etPotencia)
        etColor = findViewById(R.id.etColor)

        findViewById<View>(R.id.cardFotoMoto).setOnClickListener {
            elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        motoOriginal?.let { rellenar(it) }
    }

    private fun rellenar(m: MotoResponse) {
        camposMoto.poner(m.marca, m.modelo)
        etApodo.setText(m.apodo.orEmpty())
        etAnio.setText(m.anio?.toString().orEmpty())
        etCilindrada.setText(if (m.cilindrada > 0) m.cilindrada.toString() else "")
        etPotencia.setText(if (m.potencia > 0) Formato.numero(m.potencia).replace(',', '.') else "")
        etColor.setText(m.color.orEmpty())
        if (!m.fotoURL.isNullOrBlank()) {
            ivFoto.visibility = View.VISIBLE
            layoutFotoVacia.visibility = View.GONE
            ivFoto.load(m.fotoURL) { crossfade(true) }
        }
    }

    private fun texto(et: TextInputEditText) = et.text?.toString()?.trim().orEmpty()

    /** Lee y valida el formulario; los errores se muestran en su campo. */
    private fun leerFormulario(): MotoRequest? {
        listOf(tilMarca, tilModelo, tilAnio, tilCilindrada, tilPotencia).forEach { it.error = null }
        var ok = true
        if (camposMoto.marca.isEmpty()) { tilMarca.error = "Escribe la marca"; ok = false }
        if (camposMoto.modelo.isEmpty()) { tilModelo.error = "Escribe el modelo"; ok = false }

        val anio = texto(etAnio).takeIf { it.isNotEmpty() }?.toIntOrNull()
        val anioMax = Calendar.getInstance().get(Calendar.YEAR) + 1
        if (texto(etAnio).isNotEmpty() && (anio == null || anio !in 1900..anioMax)) {
            tilAnio.error = "Año no válido"; ok = false
        }
        val cilindrada = texto(etCilindrada).takeIf { it.isNotEmpty() }?.toIntOrNull()
        if (texto(etCilindrada).isNotEmpty() && (cilindrada == null || cilindrada !in 0..3000)) {
            tilCilindrada.error = "Entre 0 y 3000"; ok = false
        }
        val potencia = texto(etPotencia).replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if (texto(etPotencia).isNotEmpty() && (potencia == null || potencia !in 0.0..500.0)) {
            tilPotencia.error = "Entre 0 y 500"; ok = false
        }
        if (!ok) return null

        return MotoRequest(
            marca = camposMoto.marca,
            modelo = camposMoto.modelo,
            apodo = texto(etApodo).ifEmpty { null },
            anio = anio,
            cilindrada = cilindrada,
            color = texto(etColor).ifEmpty { null },
            potencia = potencia
        )
    }

    private fun hayCambios(): Boolean {
        if (fotoNueva != null) return true
        val m = motoOriginal
            ?: return camposMoto.marca.isNotEmpty() || camposMoto.modelo.isNotEmpty() ||
                listOf(etApodo, etAnio, etCilindrada, etPotencia, etColor).any { texto(it).isNotEmpty() }
        return camposMoto.marca != m.marca || camposMoto.modelo != m.modelo || texto(etApodo) != m.apodo.orEmpty() ||
            texto(etAnio) != m.anio?.toString().orEmpty() || texto(etColor) != m.color.orEmpty() ||
            texto(etCilindrada) != (if (m.cilindrada > 0) m.cilindrada.toString() else "") ||
            texto(etPotencia).replace(',', '.') != (if (m.potencia > 0) Formato.numero(m.potencia).replace(',', '.') else "")
    }

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun guardar() {
        if (guardando) return
        val datos = leerFormulario() ?: return
        setGuardando(true)

        val original = motoOriginal
        val llamada = if (original == null) {
            RetrofitClient.api.crearMoto(token, datos)
        } else {
            RetrofitClient.api.editarMoto(token, original.id, datos)
        }
        llamada.enqueue(object : Callback<MotoResponse> {
            override fun onResponse(call: Call<MotoResponse>, response: Response<MotoResponse>) {
                if (isFinishing || isDestroyed) return
                val guardada = response.body()
                if (response.isSuccessful && guardada != null) {
                    motoOriginal = guardada // si falla la foto, el reintento ya edita en vez de crear otra
                    val foto = fotoNueva
                    if (foto != null) subirFoto(guardada, foto) else terminar(guardada)
                } else {
                    setGuardando(false)
                    errorAlGuardar(response.mensajeError() ?: "No se pudo guardar la moto")
                }
            }

            override fun onFailure(call: Call<MotoResponse>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setGuardando(false)
                errorAlGuardar("No se pudo guardar la moto. Revisa tu conexión.")
            }
        })
    }

    private fun subirFoto(moto: MotoResponse, foto: Uri) {
        SubidaFotos.preparar(this, foto) { parte ->
            if (isFinishing || isDestroyed) return@preparar
            if (parte == null) {
                setGuardando(false)
                fotoNueva = null
                errorAlGuardar("La moto se guardó, pero no se pudo leer la foto")
                return@preparar
            }
            RetrofitClient.api.subirFotoMoto(token, moto.id, parte).enqueue(object : Callback<MotoResponse> {
                override fun onResponse(call: Call<MotoResponse>, response: Response<MotoResponse>) {
                    if (isFinishing || isDestroyed) return
                    val conFoto = response.body()
                    if (response.isSuccessful && conFoto != null) {
                        terminar(conFoto)
                    } else {
                        setGuardando(false)
                        errorAlGuardar(response.mensajeError() ?: "La moto se guardó, pero no se pudo subir la foto")
                    }
                }

                override fun onFailure(call: Call<MotoResponse>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    setGuardando(false)
                    errorAlGuardar("La moto se guardó, pero no se pudo subir la foto. Revisa tu conexión.")
                }
            })
        }
    }

    private fun terminar(moto: MotoResponse) {
        AvisoMoto.quitar(this)
        val mensaje = if (intent.hasExtra(EXTRA_MOTO)) "Moto actualizada" else "Moto «${moto.nombre}» añadida"
        setResult(Activity.RESULT_OK, Intent().putExtra(MotoDetalleActivity.EXTRA_MENSAJE, mensaje))
        finish()
    }

    private fun errorAlGuardar(mensaje: String) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAnchorView(btnGuardar)
            .setAction("Reintentar") { guardar() }
            .show()
    }

    private fun setGuardando(activo: Boolean) {
        guardando = activo
        btnGuardar.isEnabled = !activo
        btnGuardar.text = if (activo) "Guardando…" else "Guardar moto"
    }
}
