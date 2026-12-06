package com.example.trackifyandroidstudio

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class HistorialActivity : AppCompatActivity() {

    private lateinit var rvRutas: RecyclerView
    private lateinit var tvEstadoHistorial: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historial)

        rvRutas = findViewById(R.id.rvRutas)
        tvEstadoHistorial = findViewById(R.id.tvEstadoHistorial)
        rvRutas.layoutManager = LinearLayoutManager(this)

        cargarRutas()
    }

    private fun cargarRutas() {
        val token = SessionManager(this).obtenerToken() ?: ""

        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (response.isSuccessful && response.body() != null) {
                    val lista = response.body()!!
                    if (lista.isEmpty()) {
                        tvEstadoHistorial.text = "Aún no tienes rutas guardadas."
                    } else {
                        tvEstadoHistorial.text = "Total: ${lista.size} rutas registradas"
                        rvRutas.adapter = RutaAdapter(lista)
                    }
                } else {
                    tvEstadoHistorial.text = "Error al cargar: ${response.code()}"
                }
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                tvEstadoHistorial.text = "Sin conexión con el servidor"
                Toast.makeText(this@HistorialActivity, "Error: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }
}