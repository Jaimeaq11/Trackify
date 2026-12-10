package com.example.trackifyandroidstudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.canhub.cropper.CropImageContract
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class OnboardingActivity : AppCompatActivity() {

    private var nombreInput = ""
    private var paisInput = ""
    private var fotoUriInput = ""
    private var bioInput = ""

    private var ivPreviewRef: ImageView? = null

    // Abre la galería y después el panel para encuadrar la foto (zoom, mover, girar)
    @Suppress("DEPRECATION")
    private val seleccionarImagenLauncher = registerForActivityResult(CropImageContract()) { resultado ->
        val recorte = resultado.uriContent
        if (resultado.isSuccessful && recorte != null) {
            val guardada = FotoPerfilHelper.guardarRecorte(this, recorte)
            if (guardada == null) {
                Toast.makeText(this, "No se pudo guardar la foto", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            fotoUriInput = guardada
            ivPreviewRef?.let { img ->
                img.setPadding(0, 0, 0, 0)
                img.imageTintList = null
                img.setImageURI(Uri.parse(guardada))
            }
        } else if (resultado.error != null) {
            Toast.makeText(this, "No se pudo recortar la foto", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)

        // Parte de lo que ya haya en la sesión (p. ej. nombre y foto de Google)
        // para no borrarlo al saltar o terminar el onboarding
        val session = SessionManager(this)
        nombreInput = session.obtenerNombre()
        paisInput = session.obtenerPais()
        bioInput = session.obtenerBiografia()
        fotoUriInput = session.obtenerFotoUri()

        val tvPaso = findViewById<TextView>(R.id.tvPasoOnboarding)
        val progress = findViewById<LinearProgressIndicator>(R.id.progressOnboarding)
        val viewPager = findViewById<ViewPager2>(R.id.viewPagerOnboarding)
        val btnSaltar = findViewById<MaterialButton>(R.id.btnSaltarOnboarding)
        val btnAnterior = findViewById<MaterialButton>(R.id.btnAnteriorOnboarding)
        val btnSiguiente = findViewById<MaterialButton>(R.id.btnSiguienteOnboarding)

        viewPager.adapter = OnboardingPagerAdapter()
        viewPager.setPageTransformer(Animaciones.transicionPaginas)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val pasoActual = position + 1
                tvPaso.text = "PASO $pasoActual DE 4"
                progress.setProgress(pasoActual, true)

                Animaciones.mostrar(btnAnterior, position > 0)
                btnSiguiente.text = if (position == 3) "Empezar" else "Siguiente"
            }
        })

        btnSaltar.setOnClickListener {
            guardarYEntrar()
        }

        btnAnterior.setOnClickListener {
            if (viewPager.currentItem > 0) {
                viewPager.currentItem -= 1
            }
        }

        btnSiguiente.setOnClickListener {
            if (viewPager.currentItem < 3) {
                viewPager.currentItem += 1
            } else {
                guardarYEntrar()
            }
        }
    }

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

    private inner class OnboardingPagerAdapter : RecyclerView.Adapter<OnboardingPagerAdapter.StepViewHolder>() {

        inner class StepViewHolder(view: View) : RecyclerView.ViewHolder(view)

        override fun getItemCount(): Int = 4

        override fun getItemViewType(position: Int): Int = position

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StepViewHolder {
            val layoutId = when (viewType) {
                0 -> R.layout.page_onboarding_nombre
                1 -> R.layout.page_onboarding_pais
                2 -> R.layout.page_onboarding_foto
                else -> R.layout.page_onboarding_bio
            }
            val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
            return StepViewHolder(view)
        }

        override fun onBindViewHolder(holder: StepViewHolder, position: Int) {
            when (position) {
                0 -> {
                    val etNombre = holder.itemView.findViewById<TextInputEditText>(R.id.etOnbNombre)
                    etNombre.setText(nombreInput)
                    etNombre.doAfterTextChanged { nombreInput = it?.toString().orEmpty() }
                }
                1 -> {
                    val actvPais = holder.itemView.findViewById<MaterialAutoCompleteTextView>(R.id.actvOnbPais)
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
                2 -> {
                    val ivPreview = holder.itemView.findViewById<ImageView>(R.id.ivOnbFotoPreview)
                    val btnElegir = holder.itemView.findViewById<MaterialButton>(R.id.btnElegirFotoOnb)
                    val cardFoto = holder.itemView.findViewById<MaterialCardView>(R.id.cardSeleccionarFotoOnb)
                    ivPreviewRef = ivPreview

                    if (fotoUriInput.isNotEmpty()) {
                        ivPreview.setPadding(0, 0, 0, 0)
                        ivPreview.imageTintList = null
                        FotoPerfilHelper.cargarEn(ivPreview, fotoUriInput)
                    }

                    val abrirGaleria = View.OnClickListener {
                        seleccionarImagenLauncher.launch(FotoPerfilHelper.opcionesRecorte())
                    }
                    btnElegir.setOnClickListener(abrirGaleria)
                    cardFoto.setOnClickListener(abrirGaleria)
                }
                3 -> {
                    val etBio = holder.itemView.findViewById<TextInputEditText>(R.id.etOnbBio)
                    etBio.setText(bioInput)
                    etBio.doAfterTextChanged { bioInput = it?.toString().orEmpty() }
                }
            }
        }
    }
}