package com.example.trackifyandroidstudio

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Edición del perfil a pantalla completa: ✕ arriba (pregunta si hay cambios sin guardar) y Guardar abajo. */
class EditarPerfilActivity : AppCompatActivity() {

    companion object {
        val PAISES = listOf(
            "España", "México", "Argentina", "Colombia", "Chile",
            "Perú", "Portugal", "Francia", "Italia", "Alemania",
            "Reino Unido", "Estados Unidos", "Otro"
        )
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View
    private lateinit var btnGuardar: MaterialButton
    private lateinit var ivFoto: ImageView
    private lateinit var tvIniciales: TextView
    private lateinit var tilNombre: TextInputLayout
    private lateinit var etNombre: TextInputEditText
    private lateinit var actvPais: MaterialAutoCompleteTextView
    private lateinit var etBio: TextInputEditText

    private var fotoUri = ""
    private var guardando = false

    private val selectorFoto = SelectorFotoPerfil(this) { foto ->
        fotoUri = foto
        mostrarFoto()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_perfil)

        sessionManager = SessionManager(this)

        rootView = findViewById(R.id.rootEditarPerfil)
        prepararFormulario(::cerrar)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnGuardar.setOnClickListener { guardar() }
        ivFoto = findViewById(R.id.ivFotoEditar)
        tvIniciales = findViewById(R.id.tvInicialesEditar)
        tilNombre = findViewById(R.id.tilNombreEditar)
        etNombre = findViewById(R.id.etNombreEditar)
        actvPais = findViewById(R.id.actvPaisEditar)
        etBio = findViewById(R.id.etBioEditar)

        // Datos actuales
        etNombre.setText(sessionManager.obtenerNombre())
        actvPais.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, PAISES))
        actvPais.setText(sessionManager.obtenerPais(), false)
        etBio.setText(sessionManager.obtenerBiografia())
        fotoUri = sessionManager.obtenerFotoUri()
        mostrarFoto()

        etNombre.doAfterTextChanged { tilNombre.error = null }

        val abrirGaleria = View.OnClickListener { selectorFoto.abrir() }
        findViewById<MaterialCardView>(R.id.cardFotoEditar).setOnClickListener(abrirGaleria)
        findViewById<MaterialButton>(R.id.btnCambiarFoto).setOnClickListener(abrirGaleria)
    }

    private fun mostrarFoto() {
        if (fotoUri.isNotEmpty()) {
            ivFoto.visibility = View.VISIBLE
            tvIniciales.visibility = View.GONE
            FotoPerfilHelper.cargarEn(ivFoto, fotoUri) { mostrarIniciales() }
            return
        }
        mostrarIniciales()
    }

    private fun mostrarIniciales() {
        ivFoto.visibility = View.GONE
        tvIniciales.visibility = View.VISIBLE
        val base = etNombre.text?.toString().orEmpty().ifBlank { sessionManager.obtenerEmail() }
        tvIniciales.text = base.trim().firstOrNull()?.uppercase() ?: "P"
    }

    private fun nombre() = etNombre.text?.toString()?.trim().orEmpty()
    private fun pais() = actvPais.text?.toString()?.trim().orEmpty()
    private fun bio() = etBio.text?.toString()?.trim().orEmpty()

    private fun hayCambios(): Boolean =
        nombre() != sessionManager.obtenerNombre() ||
            pais() != sessionManager.obtenerPais() ||
            bio() != sessionManager.obtenerBiografia() ||
            fotoUri != sessionManager.obtenerFotoUri()

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun guardar() {
        if (guardando) return
        if (nombre().isEmpty()) {
            tilNombre.error = "Escribe tu nombre o alias"
            etNombre.requestFocus()
            return
        }
        if (!hayCambios()) {
            finish()
            return
        }

        val token = sessionManager.obtenerToken() ?: return
        setGuardando(true)

        // Si hay foto nueva recortada en el móvil, primero se sube al servidor
        FotoPerfilHelper.subirSiEsLocal(this, token, fotoUri) { url ->
            if (isFinishing || isDestroyed) return@subirSiEsLocal
            if (url == null) {
                setGuardando(false)
                errorAlGuardar("No se pudo subir la foto")
                return@subirSiEsLocal
            }
            enviarPerfil(token, url)
        }
    }

    private fun enviarPerfil(token: String, fotoFinal: String) {
        val req = PerfilUpdateRequest(nombre(), pais(), bio(), fotoFinal)
        RetrofitClient.api.actualizarPerfil("Bearer $token", req).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                setGuardando(false)
                if (response.isSuccessful) {
                    fotoUri = fotoFinal
                    sessionManager.actualizarPerfilLocal(nombre(), pais(), bio(), fotoFinal)
                    setResult(RESULT_OK)
                    finish()
                } else {
                    errorAlGuardar("No se pudo guardar el perfil")
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                setGuardando(false)
                errorAlGuardar("No se pudo guardar el perfil. Revisa tu conexión.")
            }
        })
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
        btnGuardar.text = if (activo) "Guardando…" else "Guardar cambios"
    }
}
