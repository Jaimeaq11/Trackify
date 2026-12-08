package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class HistorialFragment : Fragment(R.layout.fragment_historial) {

    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progressHistorial: LinearProgressIndicator
    private lateinit var rvRutas: RecyclerView
    private lateinit var layoutEstadoVacio: LinearLayout
    private lateinit var tvEstadoHistorial: TextView

    private val detalleRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            cargarRutas()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        topAppBar = view.findViewById(R.id.topAppBarHistorial)
        progressHistorial = view.findViewById(R.id.progressHistorial)
        rvRutas = view.findViewById(R.id.rvRutas)
        layoutEstadoVacio = view.findViewById(R.id.layoutEstadoVacio)
        tvEstadoHistorial = view.findViewById(R.id.tvEstadoHistorial)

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

        progressHistorial.visibility = View.VISIBLE
        topAppBar.subtitle = "Sincronizando..."

        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE

                if (response.isSuccessful && response.body() != null) {
                    val lista = response.body()!!
                    if (lista.isEmpty()) {
                        topAppBar.subtitle = "0 rutas registradas"
                        rvRutas.visibility = View.GONE
                        layoutEstadoVacio.visibility = View.VISIBLE
                        tvEstadoHistorial.text = "Aún no tienes rutas guardadas.\nSal a rodar desde la pestaña Telemetría."
                    } else {
                        val etiqueta = if (lista.size == 1) "1 ruta registrada" else "${lista.size} rutas registradas"
                        topAppBar.subtitle = etiqueta
                        layoutEstadoVacio.visibility = View.GONE
                        rvRutas.visibility = View.VISIBLE
                        rvRutas.adapter = RutaAdapter(lista) { rutaSeleccionada ->
                            val intent = Intent(requireContext(), RutaDetalleActivity::class.java).apply {
                                putExtra(RutaDetalleActivity.EXTRA_RUTA, rutaSeleccionada)
                            }
                            detalleRutaLauncher.launch(intent)
                        }
                    }
                } else {
                    topAppBar.subtitle = "Error ${response.code()}"
                    rvRutas.visibility = View.GONE
                    layoutEstadoVacio.visibility = View.VISIBLE
                    tvEstadoHistorial.text = "Error al cargar las rutas (${response.code()})"
                }
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE
                topAppBar.subtitle = "Sin conexión"
                rvRutas.visibility = View.GONE
                layoutEstadoVacio.visibility = View.VISIBLE
                tvEstadoHistorial.text = "Sin conexión con el servidor"
                Toast.makeText(requireContext(), "Error: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }
}