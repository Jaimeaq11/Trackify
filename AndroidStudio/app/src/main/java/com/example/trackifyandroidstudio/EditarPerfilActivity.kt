package com.example.trackifyandroidstudio

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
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
    private lateinit var tilUsuario: TextInputLayout
    private lateinit var etUsuario: TextInputEditText
    private lateinit var actvPais: MaterialAutoCompleteTextView
    private lateinit var etBio: TextInputEditText

    private var fotoUri = ""
    private var guardando = false
    /** Lo que había antes de editar, para saber qué se ha tocado. */
    private lateinit var antes: DatosPerfil
    /** Hasta tener lo del servidor no se guarda: se pisaría lo que se haya cambiado en la web. */
    private var alDia = false
    /** El @usuario que tiene ahora; null si no está en la comunidad, y entonces su campo no sale. */
    private var nombreUsuario: String? = null
    private var campoUsuario: CampoUsuario? = null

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
        tilUsuario = findViewById(R.id.tilUsuarioEditar)
        etUsuario = findViewById(R.id.etUsuarioEditar)
        actvPais = findViewById(R.id.actvPaisEditar)
        etBio = findViewById(R.id.etBioEditar)

        // Datos actuales
        antes = sessionManager.obtenerPerfil().recortado()
        actvPais.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, PAISES))
        pintar(antes)

        etNombre.doAfterTextChanged { tilNombre.error = null }
        cargarNombreUsuario()
        cargarPerfil(alFallar = {}) {} // si falla, se vuelve a pedir al guardar

        val abrirGaleria = View.OnClickListener { selectorFoto.abrir() }
        findViewById<MaterialCardView>(R.id.cardFotoEditar).setOnClickListener(abrirGaleria)
        findViewById<MaterialButton>(R.id.btnCambiarFoto).setOnClickListener(abrirGaleria)
    }

    private fun pintar(datos: DatosPerfil) {
        // Solo si cambia: poner el texto otra vez mueve el cursor a quien esté escribiendo
        if (nombre() != datos.nombre) etNombre.setText(datos.nombre)
        actvPais.setText(datos.pais, false)
        if (bio() != datos.biografia) etBio.setText(datos.biografia)
        fotoUri = datos.fotoURL
        mostrarFoto()
    }

    /** Trae lo que haya en el servidor sin tocar lo que ya se haya escrito aquí. */
    private fun cargarPerfil(alFallar: (String) -> Unit, alTerminar: () -> Unit) {
        val token = sessionManager.obtenerToken() ?: return
        RetrofitClient.api.obtenerPerfil("Bearer $token").responder(this, alFallar) { recibido ->
            val servidor = recibido?.recortado() ?: return@responder alFallar("Algo ha fallado. Inténtalo de nuevo.")
            if (!alDia) {
                val escrito = formulario()
                val mezcla = escrito.conLoDelServidor(antes, servidor)
                antes = servidor
                alDia = true
                sessionManager.guardarPerfil(servidor)
                if (mezcla != escrito) pintar(mezcla)
            }
            alTerminar()
        }
    }

    private fun formulario() = DatosPerfil(nombre(), pais(), bio(), fotoUri)

    /** Solo para quien está en la comunidad. Si no se puede cargar, el resto del perfil se edita igual. */
    private fun cargarNombreUsuario() {
        if (!sessionManager.enComunidad()) return
        RetrofitClient.comunidad.estado().responder(this, alFallar = {}) { estado ->
            if (estado?.activo != true) return@responder
            nombreUsuario = estado.nombreUsuario
            if (etUsuario.text.isNullOrEmpty()) etUsuario.setText(estado.nombreUsuario)
            campoUsuario = CampoUsuario(
                this, tilUsuario, etUsuario, findViewById(R.id.btnReintentarUsuario), propio = { nombreUsuario }, alCambiar = ::pintarBoton
            ).apply { revisar() }
            tilUsuario.isVisible = true
        }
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

    private fun usuario() = limpiarNombre(etUsuario.text?.toString().orEmpty())
    private fun cambiaUsuario() = nombreUsuario != null && usuario() != nombreUsuario
    private fun usuarioListo() = !cambiaUsuario() || campoUsuario?.libre == true

    private fun hayCambios(): Boolean = cambiaUsuario() || formulario() != antes

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun guardar() {
        if (guardando) return
        if (nombre().isEmpty()) {
            tilNombre.error = "Escribe tu nombre o apodo"
            etNombre.requestFocus()
            return
        }
        if (!hayCambios()) {
            finish()
            return
        }
        if (!usuarioListo()) { // desde «Reintentar», con el botón apagado
            etUsuario.requestFocus()
            return
        }
        if (!alDia) {
            setGuardando(true)
            cargarPerfil(alFallar = {
                setGuardando(false)
                errorAlGuardar(it)
            }) {
                setGuardando(false)
                guardar()
            }
            return
        }
        if (cambiaUsuario()) guardarUsuario() else guardarPerfil()
    }

    /** Lo primero, porque es lo único que puede no valer: si lo acaban de coger, no se guarda nada más hasta cambiarlo. */
    private fun guardarUsuario() {
        setGuardando(true)
        val nuevo = usuario()
        RetrofitClient.comunidad.cambiarNombre(NombreUsuario(nuevo)).responder(this, alFallar = { motivo ->
            setGuardando(false)
            if (esDelNombreUsuario(motivo)) campoUsuario?.rechazar(motivo) else errorAlGuardar(motivo)
        }) { estado ->
            nombreUsuario = nuevo
            campoUsuario?.revisar()
            estado?.let { Comunidad.guardar(this, it) }
            guardarPerfil()
        }
    }

    private fun guardarPerfil() {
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
        val req = formulario().copy(fotoURL = fotoFinal)
        RetrofitClient.api.actualizarPerfil("Bearer $token", req).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                setGuardando(false)
                if (response.isSuccessful) {
                    fotoUri = fotoFinal
                    sessionManager.guardarPerfil(req)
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
        pintarBoton()
    }

    /** Un @usuario sin comprobar solo impide guardar si se ha cambiado: sin conexión, lo demás se edita igual. */
    private fun pintarBoton() {
        btnGuardar.isEnabled = !guardando && usuarioListo()
        btnGuardar.text = if (guardando) "Guardando…" else "Guardar cambios"
    }
}
