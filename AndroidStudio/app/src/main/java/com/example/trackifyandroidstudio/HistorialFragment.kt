package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class HistorialFragment : Fragment(R.layout.fragment_historial) {

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progressHistorial: LinearProgressIndicator
    private lateinit var rvRutas: RecyclerView
    private lateinit var layoutEstadoVacio: LinearLayout
    private lateinit var ivEstado: ImageView
    private lateinit var tvTituloEstado: TextView
    private lateinit var tvEstadoHistorial: TextView
    private lateinit var btnAccionEstado: MaterialButton
    private var yaAnimado = false

    private val detalleRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            cargarRutas()
            resultado.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let { mensaje ->
                Snackbar.make(rootView, mensaje, Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view.findViewById(R.id.rootHistorial)
        topAppBar = view.findViewById(R.id.topAppBarHistorial)
        progressHistorial = view.findViewById(R.id.progressHistorial)
        rvRutas = view.findViewById(R.id.rvRutas)
        layoutEstadoVacio = view.findViewById(R.id.layoutEstadoVacio)
        ivEstado = view.findViewById(R.id.ivEstadoHistorial)
        tvTituloEstado = view.findViewById(R.id.tvTituloEstadoHistorial)
        tvEstadoHistorial = view.findViewById(R.id.tvEstadoHistorial)
        btnAccionEstado = view.findViewById(R.id.btnAccionEstadoHistorial)

        rvRutas.layoutManager = LinearLayoutManager(requireContext())

        view.findViewById<MaterialButton>(R.id.btnRecargarRutas).setOnClickListener {
            cargarRutas()
        }

        cargarRutas()
    }

    fun recargarSiExiste() {
        if (isAdded) {
            cargarRutas()
        }
    }

    private fun cargarRutas() {
        val ctx = context ?: return
        val token = SessionManager(ctx).obtenerToken() ?: ""

        // Estado: cargando (la lista anterior se mantiene visible mientras tanto)
        progressHistorial.visibility = View.VISIBLE
        if (rvRutas.adapter == null) layoutEstadoVacio.visibility = View.GONE

        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE

                val lista = response.body()
                when {
                    !response.isSuccessful || lista == null -> mostrarError()
                    lista.isEmpty() -> mostrarVacio()
                    else -> mostrarRutas(lista)
                }
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE
                mostrarError()
            }
        })
    }

    private fun mostrarRutas(lista: List<RutaResponse>) {
        topAppBar.subtitle = if (lista.size == 1) "1 ruta" else "${lista.size} rutas"
        layoutEstadoVacio.visibility = View.GONE
        rvRutas.visibility = View.VISIBLE
        // Las tarjetas entran escalonadas solo la primera vez, no en cada recarga
        val primeraCarga = !yaAnimado
        yaAnimado = true
        rvRutas.adapter = RutaAdapter(lista, animarEntrada = primeraCarga) { rutaSeleccionada ->
            val intent = Intent(requireContext(), RutaDetalleActivity::class.java).apply {
                putExtra(RutaDetalleActivity.EXTRA_RUTA, rutaSeleccionada)
            }
            detalleRutaLauncher.launch(intent)
        }
    }

    private fun mostrarVacio() {
        topAppBar.subtitle = null
        rvRutas.adapter = null
        rvRutas.visibility = View.GONE
        Animaciones.mostrar(layoutEstadoVacio, true)
        ivEstado.setImageResource(R.drawable.ic_routes)
        tvTituloEstado.text = "Aún no tienes rutas"
        tvEstadoHistorial.text = "Cuando grabes y guardes una salida, aparecerá aquí."
        btnAccionEstado.text = "Iniciar mi primera ruta"
        btnAccionEstado.setOnClickListener { (activity as? MainActivity)?.irATelemetria() }
    }

    private fun mostrarError() {
        topAppBar.subtitle = null
        rvRutas.adapter = null
        rvRutas.visibility = View.GONE
        Animaciones.mostrar(layoutEstadoVacio, true)
        ivEstado.setImageResource(R.drawable.ic_cloud_off)
        tvTituloEstado.text = "No se pudieron cargar tus rutas"
        tvEstadoHistorial.text = "Comprueba tu conexión a internet e inténtalo de nuevo."
        btnAccionEstado.text = "Reintentar"
        btnAccionEstado.setOnClickListener { cargarRutas() }
    }
}
