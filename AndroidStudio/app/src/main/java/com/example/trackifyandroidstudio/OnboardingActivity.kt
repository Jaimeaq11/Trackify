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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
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

    private val seleccionarImagenLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            fotoUriInput = uri.toString()
            ivPreviewRef?.let { img ->
                img.setPadding(0, 0, 0, 0)
                img.imageTintList = null
                img.setImageURI(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_onboarding)

        val tvPaso = findViewById<TextView>(R.id.tvPasoOnboarding)
        val progress = findViewById<LinearProgressIndicator>(R.id.progressOnboarding)
        val viewPager = findViewById<ViewPager2>(R.id.viewPagerOnboarding)
        val btnSaltar = findViewById<MaterialButton>(R.id.btnSaltarOnboarding)
        val btnAnterior = findViewById<MaterialButton>(R.id.btnAnteriorOnboarding)
        val btnSiguiente = findViewById<MaterialButton>(R.id.btnSiguienteOnboarding)

        viewPager.adapter = OnboardingPagerAdapter()

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val pasoActual = position + 1
                tvPaso.text = "PASO $pasoActual DE 4"
                progress.setProgress(pasoActual, true)

                btnAnterior.visibility = if (position > 0) View.VISIBLE else View.GONE
                btnSiguiente.text = if (position == 3) "Finalizar" else "Siguiente"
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
            val req = PerfilUpdateRequest(
                nombre = nombreInput.trim(),
                pais = paisInput.trim(),
                biografia = bioInput.trim(),
                fotoURL = fotoUriInput
            )
            RetrofitClient.api.actualizarPerfil("Bearer $token", req).enqueue(object : Callback<Void> {
                override fun onResponse(call: Call<Void>, response: Response<Void>) {}
                override fun onFailure(call: Call<Void>, t: Throwable) {}
            })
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
                        ivPreview.setImageURI(Uri.parse(fotoUriInput))
                    }

                    val abrirGaleria = View.OnClickListener {
                        seleccionarImagenLauncher.launch(arrayOf("image/*"))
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