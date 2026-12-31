package com.example.trackifyandroidstudio

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/** Sitios ocultos (Ajustes › Comunidad): los demás no ven las rutas cerca de ellos. Tocar uno lo edita. */
class SitiosOcultosActivity : AppCompatActivity() {

    private var sitios: List<Sitio> = emptyList()
    private lateinit var btnAnadir: MaterialButton
    private lateinit var esqueleto: Esqueleto

    private val editar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) cargar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sitios_ocultos)
        prepararPantalla(findViewById(R.id.contenidoPantalla))
        esqueleto = findViewById(R.id.esqueletoSitios)
        btnAnadir = findViewById(R.id.btnAnadirSitio)
        btnAnadir.setOnClickListener { editar.launch(SitioOcultoActivity.intent(this, primero = sitios.isEmpty())) }
        cargar()
    }

    private fun cargar() {
        findViewById<View>(R.id.vacioSitios).isVisible = false
        if (sitios.isEmpty()) esqueleto.mostrar()
        RetrofitClient.comunidad.sitios().responder(this, alFallar = { motivo ->
            esqueleto.ocultar()
            if (sitios.isNotEmpty()) avisar(motivo) else {
                btnAnadir.isVisible = false // sin saber cuáles hay, no se sabe si es el primero
                findViewById<View>(R.id.vacioSitios)
                    .pintarEstado(R.drawable.ic_cloud_off, "No se pudieron cargar", motivo, "Reintentar", ::cargar)
            }
        }) {
            esqueleto.ocultar()
            sitios = it.orEmpty()
            pintar()
        }
    }

    private fun pintar() {
        btnAnadir.isVisible = true
        findViewById<View>(R.id.tvSinSitios).isVisible = sitios.isEmpty()
        findViewById<View>(R.id.tarjetaSitios).isVisible = sitios.isNotEmpty()
        val lista = findViewById<LinearLayout>(R.id.tarjetaSitios)
        lista.removeAllViews()
        sitios.forEach { sitio ->
            val fila = layoutInflater.inflate(R.layout.item_sitio_oculto, lista, false)
            fila.findViewById<TextView>(R.id.tvSitioNombre).text = sitio.nombre
            fila.findViewById<TextView>(R.id.tvSitioDistancia).text = "${Formato.alrededor(sitio.distanciaM)} alrededor"
            fila.setOnClickListener { editar.launch(SitioOcultoActivity.intent(this, sitio)) }
            fila.findViewById<View>(R.id.btnBorrarSitio).apply {
                contentDescription = "Eliminar ${sitio.nombre}"
                setOnClickListener { confirmarBorrar(sitio) }
            }
            lista.addView(fila)
        }
    }

    private fun confirmarBorrar(sitio: Sitio) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar «${sitio.nombre}»?")
            .setMessage(
                "En las rutas que publiques desde ahora se verá esta zona. Solo quitaremos al menos los primeros y los últimos 200\u00A0m. " +
                    "En las ya publicadas seguirá oculta."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar sitio") { _, _ -> borrar(sitio) }
            .show()
            .marcarDestructivo()
    }

    private fun borrar(sitio: Sitio) =
        RetrofitClient.comunidad.borrarSitio(sitio.id).responder(this, alFallar = ::avisar) {
            sitios = sitios - sitio
            pintar()
        }

    private fun avisar(texto: String) =
        Snackbar.make(btnAnadir, texto, Snackbar.LENGTH_LONG).setAnchorView(btnAnadir).show()
}
