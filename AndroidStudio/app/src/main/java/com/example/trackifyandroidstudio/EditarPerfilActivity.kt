package com.example.trackifyandroidstudio

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.canhub.cropper.CropImageContract
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Edición del perfil a pantalla completa (antes era un diálogo con demasiados campos).
 * ✕ cierra (preguntando si hay cambios sin guardar) y "Guardar" va en la toolbar.
 */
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
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progress: LinearProgressIndicator
    private lateinit var ivFoto: ImageView
    private lateinit var tvIniciales: TextView
    private lateinit var tilNombre: TextInputLayout
    private lateinit var etNombre: TextInputEditText
    private lateinit var actvPais: MaterialAutoCompleteTextView
    private lateinit var etBio: TextInputEditText

    private var fotoUri = ""
    private var guardando = false

    // Abre la galería y después el panel para encuadrar la foto (zoom, mover, girar)
    @Suppress("DEPRECATION")
    private val elegirFotoLauncher = registerForActivityResult(CropImageContract()) { resultado ->
        val recorte = resultado.uriContent
        if (resultado.isSuccessful && recorte != null) {
            val guardada = FotoPerfilHelper.guardarRecorte(this, recorte)
            if (guardada != null) {
                fotoUri = guardada
                mostrarFoto()
            } else {
                Snackbar.make(rootView, "No se pudo guardar la foto", Snackbar.LENGTH_LONG).show()
            }
        } else if (resultado.error != null) {
            Snackbar.make(rootView, "No se pudo recortar la foto", Snackbar.LENGTH_LONG).show()
        }
        // Si el usuario cancela, no hacemos nada y se queda la foto que había
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_perfil)

        sessionManager = SessionManager(this)

        rootView = findViewById(R.id.rootEditarPerfil)
        val appBar = findViewById<AppBarLayout>(R.id.appBarEditarPerfil)
        val scroll = findViewById<View>(R.id.scrollEditarPerfil)
        ViewCompat.setOnApplyWindowInsetsListener(appBar) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bottom = maxOf(
                insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom,
                insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            )
            view.updatePadding(bottom = bottom)
            insets
        }

        topAppBar = findViewById(R.id.topAppBarEditarPerfil)
        progress = findViewById(R.id.progressEditarPerfil)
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
        findViewById<TextInputEditText>(R.id.etEmailEditar).setText(sessionManager.obtenerEmail())
        fotoUri = sessionManager.obtenerFotoUri()
        mostrarFoto()

        etNombre.doAfterTextChanged { tilNombre.error = null }

        val abrirGaleria = View.OnClickListener { elegirFotoLauncher.launch(FotoPerfilHelper.opcionesRecorte()) }
        findViewById<MaterialCardView>(R.id.cardFotoEditar).setOnClickListener(abrirGaleria)
        findViewById<MaterialButton>(R.id.btnCambiarFoto).setOnClickListener(abrirGaleria)

        topAppBar.setNavigationOnClickListener { cerrar() }
        topAppBar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.accion_guardar_perfil) {
                guardar()
                true
            } else {
                false
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = cerrar()
        })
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
        if (!hayCambios()) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Descartar cambios?")
            .setMessage("Los cambios que has hecho en tu perfil no se guardarán.")
            .setNegativeButton("Seguir editando", null)
            .setPositiveButton("Descartar") { _, _ -> finish() }
            .show()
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
            .setAction("Reintentar") { guardar() }
            .show()
    }

    private fun setGuardando(activo: Boolean) {
        guardando = activo
        progress.visibility = if (activo) View.VISIBLE else View.GONE
        topAppBar.menu.findItem(R.id.accion_guardar_perfil)?.isEnabled = !activo
    }
}
