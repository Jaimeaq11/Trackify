package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Mis motos: lista de motos del piloto con su dispositivo Trackify. Se llega desde Perfil. */
class MotosActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var progress: LinearProgressIndicator
    private lateinit var rvMotos: RecyclerView
    private lateinit var layoutEstado: View
    private lateinit var ivEstado: ImageView
    private lateinit var tvTituloEstado: TextView
    private lateinit var tvEstado: TextView
    private lateinit var btnReintentar: MaterialButton
    private val adapter = MotoAdapter { moto -> abrirDetalle.launch(MotoDetalleActivity.intent(this, moto.id)) }

    // Al volver del detalle o del formulario se recarga la lista (y el mensaje, si lo hay, va en un Snackbar)
    private val abrirDetalle = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        resultado.data?.getStringExtra(MotoDetalleActivity.EXTRA_MENSAJE)?.let {
            Snackbar.make(rootView, it, Snackbar.LENGTH_SHORT).show()
        }
        cargarMotos()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_motos)

        rootView = findViewById(R.id.rootMotos)
        progress = findViewById(R.id.progressMotos)
        rvMotos = findViewById(R.id.rvMotos)
        layoutEstado = findViewById(R.id.layoutEstadoMotos)
        ivEstado = findViewById(R.id.ivEstadoMotos)
        tvTituloEstado = findViewById(R.id.tvTituloEstadoMotos)
        tvEstado = findViewById(R.id.tvEstadoMotos)
        btnReintentar = findViewById(R.id.btnReintentarMotos)
        val fab = findViewById<ExtendedFloatingActionButton>(R.id.fabAnadirMoto)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appBarMotos)) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(fab) { view, insets ->
            val abajo = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            (view.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin =
                abajo + (20 * resources.displayMetrics.density).toInt()
            insets
        }

        findViewById<MaterialToolbar>(R.id.topAppBarMotos).setNavigationOnClickListener { finish() }
        rvMotos.layoutManager = LinearLayoutManager(this)
        rvMotos.adapter = adapter
        btnReintentar.setOnClickListener { cargarMotos() }
        fab.setOnClickListener { abrirDetalle.launch(Intent(this, MotoFormActivity::class.java)) }

        cargarMotos()
    }

    private fun cargarMotos() {
        val token = SessionManager(this).obtenerToken() ?: return
        progress.visibility = View.VISIBLE
        RetrofitClient.api.obtenerMotos("Bearer $token").enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                if (isFinishing || isDestroyed) return
                progress.visibility = View.GONE
                val motos = response.body()
                if (!response.isSuccessful || motos == null) {
                    mostrarError()
                    return
                }
                // De paso se refrescan los dispositivos propios (para conectar solo a ellos)
                SessionManager(this@MotosActivity).guardarDispositivos(motos.mapNotNull { it.dispositivoSerie }.toSet())
                SessionManager(this@MotosActivity).guardarMotos(motos.map { it.id })
                adapter.motos = motos
                rvMotos.visibility = if (motos.isEmpty()) View.GONE else View.VISIBLE
                if (motos.isEmpty()) {
                    mostrarEstado(
                        "Aún no tienes motos",
                        "Añade tu moto y vincula su dispositivo Trackify para empezar a grabar rutas.",
                        error = false
                    )
                } else {
                    layoutEstado.visibility = View.GONE
                }
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                progress.visibility = View.GONE
                mostrarError()
            }
        })
    }

    private fun mostrarError() {
        if (adapter.motos.isNotEmpty()) {
            Snackbar.make(rootView, "No se pudieron actualizar tus motos", Snackbar.LENGTH_LONG)
                .setAction("Reintentar") { cargarMotos() }
                .show()
            return
        }
        rvMotos.visibility = View.GONE
        mostrarEstado("No se pudo conectar con el servidor", "Revisa tu conexión e inténtalo de nuevo.", error = true)
    }

    private fun mostrarEstado(titulo: String, texto: String, error: Boolean) {
        ivEstado.setImageResource(if (error) R.drawable.ic_cloud_off else R.drawable.ic_moto)
        tvTituloEstado.text = titulo
        tvEstado.text = texto
        btnReintentar.visibility = if (error) View.VISIBLE else View.GONE
        layoutEstado.visibility = View.VISIBLE
    }

    /** Tarjeta resumida de cada moto. */
    private class MotoAdapter(private val alPulsar: (MotoResponse) -> Unit) :
        RecyclerView.Adapter<MotoAdapter.Holder>() {

        var motos: List<MotoResponse> = emptyList()
            set(valor) {
                field = valor
                @Suppress("NotifyDataSetChanged")
                notifyDataSetChanged()
            }

        class Holder(vista: View) : RecyclerView.ViewHolder(vista) {
            val ivFoto: ImageView = vista.findViewById(R.id.ivMotoFoto)
            val ivPlaceholder: ImageView = vista.findViewById(R.id.ivMotoPlaceholder)
            val tvNombre: TextView = vista.findViewById(R.id.tvMotoNombre)
            val tvDetalle: TextView = vista.findViewById(R.id.tvMotoDetalle)
            val tvDispositivo: TextView = vista.findViewById(R.id.tvMotoDispositivo)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_moto, parent, false))

        override fun getItemCount() = motos.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val moto = motos[position]
            holder.tvNombre.text = moto.nombre.ifBlank { "${moto.marca} ${moto.modelo}" }
            holder.tvDetalle.text = MotoFormato.resumen(moto)
            holder.tvDetalle.visibility = if (holder.tvDetalle.text.isEmpty()) View.GONE else View.VISIBLE
            if (moto.dispositivoSerie != null) {
                holder.tvDispositivo.text = ConexionBle.nombreBle(moto.dispositivoSerie)
                holder.tvDispositivo.alpha = 1f
            } else {
                holder.tvDispositivo.text = "Sin dispositivo"
                holder.tvDispositivo.alpha = 0.6f
            }
            MotoFormato.cargarFoto(holder.ivFoto, holder.ivPlaceholder, moto.fotoURL)
            holder.itemView.setOnClickListener { alPulsar(moto) }
        }
    }
}

/** Textos y foto de una moto, compartidos entre la lista y el detalle. */
object MotoFormato {

    /** Para la lista: "Honda CBR600RR" y debajo "2019, 600 cc" (sin repetir marca y modelo si ya son el nombre). */
    fun resumen(moto: MotoResponse): String = listOf(
        if (moto.apodo.isNullOrBlank()) "" else marcaModelo(moto),
        listOfNotNull(moto.anio?.toString(), cilindrada(moto)).joinToString(", ")
    ).filter { it.isNotBlank() }.joinToString("\n")

    /** Para la ficha del detalle: (etiqueta, valor) de los datos que tiene la moto. */
    fun datos(moto: MotoResponse): List<Pair<String, String>> = listOf(
        "Marca y modelo" to marcaModelo(moto),
        "Año" to moto.anio?.toString(),
        "Cilindrada" to cilindrada(moto),
        "Potencia" to moto.potencia.takeIf { it > 0 }?.let { "${Formato.numero(it)} CV" },
        "Color" to moto.color
    ).mapNotNull { (etiqueta, valor) -> valor?.takeIf { it.isNotBlank() }?.let { etiqueta to it } }

    private fun marcaModelo(moto: MotoResponse) = "${moto.marca} ${moto.modelo}".trim()

    private fun cilindrada(moto: MotoResponse) = moto.cilindrada.takeIf { it > 0 }?.let { "$it cc" }

    fun cargarFoto(foto: ImageView, placeholder: ImageView, url: String?) {
        if (url.isNullOrBlank()) {
            foto.visibility = View.GONE
            placeholder.visibility = View.VISIBLE
            return
        }
        foto.visibility = View.VISIBLE
        placeholder.visibility = View.GONE
        foto.load(url) {
            crossfade(true)
            listener(onError = { _, _ ->
                foto.visibility = View.GONE
                placeholder.visibility = View.VISIBLE
            })
        }
    }
}
