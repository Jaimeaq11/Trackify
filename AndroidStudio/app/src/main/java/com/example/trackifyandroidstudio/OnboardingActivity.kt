package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Bienvenida tras crear la cuenta: un dato por paso, y todos se pueden dejar en blanco.
 * La moto se pide aquí y no al iniciar una ruta, donde lo que se quiere es salir ya.
 */
class OnboardingActivity : AppCompatActivity() {

    private enum class Paso(val layout: Int) {
        NOMBRE(R.layout.page_onboarding_nombre),
        MOTO(R.layout.page_onboarding_moto),
        FOTO(R.layout.page_onboarding_foto),
        PAIS(R.layout.page_onboarding_pais),
        BIO(R.layout.page_onboarding_bio)
    }

    private var nombreInput = ""
    private var paisInput = ""
    private var fotoUriInput = ""
    private var bioInput = ""
    private var marcaInput = ""
    private var modeloInput = ""
    /** Ya creada en el servidor: si se vuelve atrás y se corrige, se edita en vez de crear otra. */
    private var motoId: Long? = null
    private var motoGuardada: Pair<String, String>? = null

    private lateinit var paginas: List<View>
    private var actual = 0
    private lateinit var progress: LinearProgressIndicator
    private lateinit var camposMoto: CamposMoto
    private lateinit var btnSiguiente: MaterialButton
    private lateinit var btnAnterior: MaterialButton
    private lateinit var btnSaltar: MaterialButton
    private var tilMarcaRef: TextInputLayout? = null
    private var tilModeloRef: TextInputLayout? = null
    private var ivPreviewRef: ImageView? = null

    private val selectorFoto = SelectorFotoPerfil(this) { foto ->
        fotoUriInput = foto
        ivPreviewRef?.let { mostrarFoto(it) }
    }

    private fun mostrarFoto(preview: ImageView) {
        preview.setPadding(0, 0, 0, 0)
        preview.imageTintList = null
        FotoPerfilHelper.cargarEn(preview, fotoUriInput)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)

        // Parte de lo que ya haya en la sesión (p. ej. nombre y foto de Google)
        // para no borrarlo al saltar o terminar el onboarding
        val session = SessionManager(this)
        nombreInput = session.obtenerNombre()
        paisInput = session.obtenerPais()
        bioInput = session.obtenerBiografia()
        fotoUriInput = session.obtenerFotoUri()

        savedInstanceState?.let {
            nombreInput = it.getString("nombre", nombreInput)
            paisInput = it.getString("pais", paisInput)
            bioInput = it.getString("bio", bioInput)
            fotoUriInput = it.getString("foto", fotoUriInput)
            marcaInput = it.getString("marca", "")
            modeloInput = it.getString("modelo", "")
            if (it.containsKey("motoId")) {
                motoId = it.getLong("motoId")
                motoGuardada = it.getString("motoMarca", "") to it.getString("motoModelo", "")
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootOnboarding)) { view, insets ->
            val margen = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.updatePadding(top = margen.top, bottom = margen.bottom)
            insets
        }

        progress = findViewById(R.id.progressOnboarding)
        btnSaltar = findViewById(R.id.btnSaltarOnboarding)
        btnAnterior = findViewById(R.id.btnAnteriorOnboarding)
        btnSiguiente = findViewById(R.id.btnSiguienteOnboarding)

        // Todos los pasos cargados y solo uno visible: se avanza con Continuar, que es quien guarda la moto
        val contenedor = findViewById<ViewGroup>(R.id.contenedorPasos)
        paginas = Paso.entries.map { paso ->
            layoutInflater.inflate(paso.layout, contenedor, false).also {
                preparar(paso, it)
                contenedor.addView(it)
            }
        }
        progress.max = paginas.size
        onBackPressedDispatcher.addCallback(this, alVolver)

        mostrarPaso(savedInstanceState?.getInt("paso") ?: 0)

        btnSaltar.setOnClickListener { guardarYEntrar() }
        btnAnterior.setOnClickListener { anterior() }
        btnSiguiente.setOnClickListener {
            if (Paso.entries[actual] == Paso.MOTO) guardarMoto() else siguiente()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("paso", actual)
        outState.putString("nombre", nombreInput)
        outState.putString("pais", paisInput)
        outState.putString("bio", bioInput)
        outState.putString("foto", fotoUriInput)
        outState.putString("marca", camposMoto.marca)
        outState.putString("modelo", camposMoto.modelo)
        motoId?.let { outState.putLong("motoId", it) }
        motoGuardada?.let { (marca, modelo) ->
            outState.putString("motoMarca", marca)
            outState.putString("motoModelo", modelo)
        }
    }

    private val alVolver = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = anterior()
    }

    private fun mostrarPaso(posicion: Int) {
        // El teclado no sigue abierto en un paso donde no se escribe
        currentFocus?.let {
            it.clearFocus()
            WindowInsetsControllerCompat(window, it).hide(WindowInsetsCompat.Type.ime())
        }
        actual = posicion
        paginas.forEachIndexed { i, pagina ->
            if (i == posicion) Animaciones.mostrar(pagina, true) else pagina.isVisible = false
        }
        progress.setProgress(posicion + 1, true)
        progress.contentDescription = "Paso ${posicion + 1} de ${paginas.size}"
        alVolver.isEnabled = posicion > 0
        btnAnterior.isVisible = posicion > 0
        btnSiguiente.text = textoSiguiente(posicion)
    }

    private fun textoSiguiente(posicion: Int) = if (posicion == Paso.entries.lastIndex) "Empezar" else "Continuar"

    private fun anterior() {
        if (btnAnterior.isEnabled) mostrarPaso(actual - 1)
    }

    private fun siguiente() {
        if (actual < Paso.entries.lastIndex) mostrarPaso(actual + 1) else guardarYEntrar()
    }

    /** En blanco se pasa de largo. Si falla se queda en el paso: no se pierde sin que lo sepa. */
    private fun guardarMoto() {
        val marca = camposMoto.marca
        val modelo = camposMoto.modelo
        tilMarcaRef?.error = if (marca.isEmpty() && modelo.isNotEmpty()) "Escribe la marca" else null
        tilModeloRef?.error = if (modelo.isEmpty() && marca.isNotEmpty()) "Escribe el modelo" else null
        if (marca.isEmpty() && modelo.isEmpty() || motoGuardada == marca to modelo) {
            siguiente()
            return
        }
        if (marca.isEmpty() || modelo.isEmpty()) return

        ocupar(true)
        val token = "Bearer " + SessionManager(this).obtenerToken().orEmpty()
        val datos = MotoRequest(marca, modelo, apodo = null, anio = null, cilindrada = null, color = null, potencia = null)
        val llamada = motoId?.let { RetrofitClient.api.editarMoto(token, it, datos) }
            ?: RetrofitClient.api.crearMoto(token, datos)
        llamada.enqueue(object : Callback<MotoResponse> {
            override fun onResponse(call: Call<MotoResponse>, response: Response<MotoResponse>) {
                if (isFinishing || isDestroyed) return
                ocupar(false)
                val moto = response.body()
                if (!response.isSuccessful || moto == null) {
                    avisar(response.mensajeError() ?: "No se pudo guardar la moto")
                    return
                }
                motoId = moto.id
                motoGuardada = marca to modelo
                siguiente()
            }

            override fun onFailure(call: Call<MotoResponse>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                ocupar(false)
                avisar("No se pudo guardar la moto. Revisa tu conexión.")
            }
        })
    }

    private fun ocupar(si: Boolean) {
        listOf(btnSiguiente, btnAnterior, btnSaltar).forEach { it.isEnabled = !si }
        btnSiguiente.text = if (si) "Guardando moto…" else textoSiguiente(actual)
    }

    private fun avisar(texto: String) =
        Snackbar.make(btnSiguiente, texto, Snackbar.LENGTH_LONG).setAnchorView(btnSiguiente).show()

    private fun guardarYEntrar() {
        val session = SessionManager(this)
        session.actualizarPerfilLocal(
            nombre = nombreInput.trim(),
            pais = paisInput.trim(),
            biografia = bioInput.trim(),
            fotoUri = fotoUriInput,
            onboardingCompletado = true
        )

        val token = session.obtenerToken()
        if (!token.isNullOrEmpty()) {
            val nombre = nombreInput.trim()
            val pais = paisInput.trim()
            val bio = bioInput.trim()
            val appContext = applicationContext
            // La foto recortada se sube primero (Supabase Storage) y luego se guarda el perfil con su URL.
            // Va en segundo plano: el usuario entra ya a la app con la foto local.
            FotoPerfilHelper.subirSiEsLocal(appContext, token, fotoUriInput) { url ->
                if (url != null && url != fotoUriInput) {
                    SessionManager(appContext).actualizarPerfilLocal(nombre, pais, bio, url)
                }
                // Si la subida falló se manda la URI local, que el servidor ignora (la foto se queda solo en el móvil)
                val req = PerfilUpdateRequest(nombre = nombre, pais = pais, biografia = bio, fotoURL = url ?: fotoUriInput)
                RetrofitClient.api.actualizarPerfil("Bearer $token", req).enqueue(object : Callback<Void> {
                    override fun onResponse(call: Call<Void>, response: Response<Void>) {}
                    override fun onFailure(call: Call<Void>, t: Throwable) {}
                })
            }
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun preparar(paso: Paso, pagina: View) {
        when (paso) {
            Paso.NOMBRE -> {
                val etNombre = pagina.findViewById<TextInputEditText>(R.id.etOnbNombre)
                etNombre.setText(nombreInput)
                etNombre.doAfterTextChanged { nombreInput = it?.toString().orEmpty() }
            }
            Paso.MOTO -> {
                tilMarcaRef = pagina.findViewById(R.id.tilOnbMarca)
                tilModeloRef = pagina.findViewById(R.id.tilOnbModelo)
                camposMoto = CamposMoto(pagina.findViewById(R.id.etOnbMarca), pagina.findViewById(R.id.etOnbModelo))
                camposMoto.poner(marcaInput, modeloInput)
            }
            Paso.PAIS -> {
                val actvPais = pagina.findViewById<MaterialAutoCompleteTextView>(R.id.actvOnbPais)
                val paises = listOf(
                    "España", "México", "Argentina", "Colombia", "Chile",
                    "Perú", "Portugal", "Francia", "Italia", "Alemania",
                    "Reino Unido", "Estados Unidos", "Otro"
                )
                val adapter = ArrayAdapter(this@OnboardingActivity, android.R.layout.simple_list_item_1, paises)
                actvPais.setAdapter(adapter)
                actvPais.setText(paisInput, false)
                actvPais.setOnItemClickListener { _, _, idx, _ ->
                    paisInput = paises[idx]
                }
            }
            Paso.FOTO -> {
                val ivPreview = pagina.findViewById<ImageView>(R.id.ivOnbFotoPreview)
                val btnElegir = pagina.findViewById<MaterialButton>(R.id.btnElegirFotoOnb)
                val cardFoto = pagina.findViewById<MaterialCardView>(R.id.cardSeleccionarFotoOnb)
                ivPreviewRef = ivPreview

                if (fotoUriInput.isNotEmpty()) mostrarFoto(ivPreview)

                val abrirGaleria = View.OnClickListener { selectorFoto.abrir() }
                btnElegir.setOnClickListener(abrirGaleria)
                cardFoto.setOnClickListener(abrirGaleria)
            }
            Paso.BIO -> {
                val etBio = pagina.findViewById<TextInputEditText>(R.id.etOnbBio)
                etBio.setText(bioInput)
                etBio.doAfterTextChanged { bioInput = it?.toString().orEmpty() }
            }
        }
    }
}
