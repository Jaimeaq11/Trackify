package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Detalle de una moto: datos, estadísticas y su dispositivo Trackify (vincular / desvincular). */
class MotoDetalleActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_MOTO_ID = "extra_moto_id"
        const val EXTRA_MENSAJE = "extra_mensaje"

        fun intent(context: Context, motoId: Long): Intent =
            Intent(context, MotoDetalleActivity::class.java).putExtra(EXTRA_MOTO_ID, motoId)
    }

    private var motoId = 0L
    private var moto: MotoResponse? = null
    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progress: LinearProgressIndicator
    private lateinit var ivFoto: ImageView
    private lateinit var ivPlaceholder: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var tvInfo: TextView
    private lateinit var tvRutas: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvLados: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var ivDispositivo: ImageView
    private lateinit var tvDispositivoNombre: TextView
    private lateinit var tvDispositivoAyuda: TextView
    private lateinit var btnVincular: MaterialButton
    private lateinit var btnDesvincular: MaterialButton
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }

    // Tras editar o vincular se recarga la moto
    private val abrirPantalla = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            setResult(Activity.RESULT_OK)
            resultado.data?.getStringExtra(EXTRA_MENSAJE)?.let { Snackbar.make(rootView, it, Snackbar.LENGTH_SHORT).show() }
            cargarMoto()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_moto_detalle)

        motoId = intent.getLongExtra(EXTRA_MOTO_ID, 0L)
        if (motoId == 0L) {
            finish()
            return
        }

        rootView = findViewById(R.id.rootMotoDetalle)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appBarMotoDetalle)) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.scrollMotoDetalle)) { view, insets ->
            view.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }

        topAppBar = findViewById(R.id.topAppBarMotoDetalle)
        topAppBar.setNavigationOnClickListener { finish() }
        topAppBar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.accion_editar_moto -> {
                    moto?.let { abrirPantalla.launch(MotoFormActivity.intentEditar(this, it)) }
                    true
                }
                R.id.accion_eliminar_moto -> { confirmarEliminar(); true }
                else -> false
            }
        }

        progress = findViewById(R.id.progressMotoDetalle)
        ivFoto = findViewById(R.id.ivMotoDetalleFoto)
        ivPlaceholder = findViewById(R.id.ivMotoDetallePlaceholder)
        tvNombre = findViewById(R.id.tvMotoDetalleNombre)
        tvInfo = findViewById(R.id.tvMotoDetalleInfo)
        tvRutas = findViewById(R.id.tvMotoStatRutas)
        tvDistancia = findViewById(R.id.tvMotoStatDistancia)
        tvTiempo = findViewById(R.id.tvMotoStatTiempo)
        tvInclinacion = findViewById(R.id.tvMotoStatInclinacion)
        tvLados = findViewById(R.id.tvMotoStatLados)
        tvVelocidad = findViewById(R.id.tvMotoStatVelocidad)
        ivDispositivo = findViewById(R.id.ivMotoDispositivo)
        tvDispositivoNombre = findViewById(R.id.tvMotoDispositivoNombre)
        tvDispositivoAyuda = findViewById(R.id.tvMotoDispositivoAyuda)
        btnVincular = findViewById(R.id.btnVincularDispositivo)
        btnDesvincular = findViewById(R.id.btnDesvincularDispositivo)

        btnVincular.setOnClickListener {
            moto?.let { abrirPantalla.launch(VincularDispositivoActivity.intent(this, it.id, it.nombre)) }
        }
        btnDesvincular.setOnClickListener { confirmarDesvincular() }

        setMenuHabilitado(false)
        cargarMoto()
    }

    private fun cargarMoto() {
        setCargando(true)
        RetrofitClient.api.obtenerMoto(token, motoId).enqueue(object : Callback<MotoDetalleResponse> {
            override fun onResponse(call: Call<MotoDetalleResponse>, response: Response<MotoDetalleResponse>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                val detalle = response.body()
                if (response.isSuccessful && detalle != null) {
                    mostrar(detalle)
                } else if (response.code() == 404) {
                    finish()
                } else {
                    errorDeRed("No se pudo cargar la moto") { cargarMoto() }
                }
            }

            override fun onFailure(call: Call<MotoDetalleResponse>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorDeRed("No se pudo cargar la moto. Revisa tu conexión.") { cargarMoto() }
            }
        })
    }

    private fun mostrar(detalle: MotoDetalleResponse) {
        val m = detalle.moto
        moto = m
        setMenuHabilitado(true)
        topAppBar.title = m.nombre
        tvNombre.text = m.nombre
        tvInfo.text = MotoFormato.resumen(m, completo = true)
        MotoFormato.cargarFoto(ivFoto, ivPlaceholder, m.fotoURL)

        val e = detalle.estadisticas
        tvRutas.text = e.rutas.toString()
        tvDistancia.text = Formato.distancia(e.distanciaKm)
        tvTiempo.text = Formato.duracion(e.segundos)
        tvInclinacion.text = Formato.inclinacion(e.inclinacionMaxima)
        tvLados.text = Formato.lados(e.inclinacionMaxIzquierda, e.inclinacionMaxDerecha)
        tvVelocidad.text = if (e.rutas > 0) {
            "Velocidad máxima registrada: ${Formato.velocidad(e.velocidadMaxima)}"
        } else {
            "Aún no hay rutas con esta moto"
        }

        val serie = m.dispositivoSerie
        val vinculado = serie != null
        val colorIcono = if (vinculado) R.color.md_theme_secondary else R.color.md_theme_onSurfaceVariant
        ivDispositivo.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this, colorIcono))
        if (serie != null) {
            tvDispositivoNombre.text = ConexionBle.nombreBle(serie)
            tvDispositivoAyuda.text = "Las rutas grabadas con este dispositivo se guardan en esta moto."
            // Se mantiene la lista local al día (conectar solo a dispositivos propios)
            SessionManager(this).añadirDispositivo(serie)
        } else {
            tvDispositivoNombre.text = "Sin dispositivo"
            tvDispositivoAyuda.text = "Vincula el dispositivo Trackify instalado en esta moto para grabar sus rutas."
        }
        btnVincular.visibility = if (vinculado) View.GONE else View.VISIBLE
        btnDesvincular.visibility = if (vinculado) View.VISIBLE else View.GONE
    }

    // ---------- Dispositivo ----------

    private fun confirmarDesvincular() {
        val serie = moto?.dispositivoSerie ?: return
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("¿Desvincular ${ConexionBle.nombreBle(serie)}?")
            .setMessage("El dispositivo dejará de estar asociado a tu cuenta y podrá vincularse a otra moto o a otra persona. Tus rutas no se borran.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Desvincular") { _, _ -> desvincular(serie) }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(this, R.color.md_theme_error))
        }
        dialog.show()
    }

    private fun desvincular(serie: String) {
        setCargando(true)
        RetrofitClient.api.desvincularDispositivo(token, serie).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                if (response.isSuccessful) {
                    SessionManager(this@MotoDetalleActivity).quitarDispositivo(serie)
                    if (ConexionBle.serieConectada == serie && !GrabacionRuta.grabando) ConexionBle.desconectar()
                    DispositivosBle.olvidar(this@MotoDetalleActivity, serie)
                    setResult(Activity.RESULT_OK)
                    Snackbar.make(rootView, "Dispositivo desvinculado", Snackbar.LENGTH_SHORT).show()
                    cargarMoto()
                } else {
                    errorDeRed(response.mensajeError() ?: "No se pudo desvincular el dispositivo") { desvincular(serie) }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorDeRed("No se pudo desvincular. Revisa tu conexión.") { desvincular(serie) }
            }
        })
    }

    // ---------- Eliminar moto ----------

    private fun confirmarEliminar() {
        val m = moto ?: return
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar «${m.nombre}»?")
            .setMessage("Se borrará la moto y se liberará su dispositivo. Tus rutas se conservan, pero sin moto asignada.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> eliminar(m) }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(this, R.color.md_theme_error))
        }
        dialog.show()
    }

    private fun eliminar(m: MotoResponse) {
        setCargando(true)
        RetrofitClient.api.eliminarMoto(token, m.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                if (response.isSuccessful) {
                    m.dispositivoSerie?.let {
                        SessionManager(this@MotoDetalleActivity).quitarDispositivo(it)
                        DispositivosBle.olvidar(this@MotoDetalleActivity, it)
                    }
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, "Moto eliminada"))
                    finish()
                } else {
                    errorDeRed(response.mensajeError() ?: "No se pudo eliminar la moto") { eliminar(m) }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorDeRed("No se pudo eliminar la moto. Revisa tu conexión.") { eliminar(m) }
            }
        })
    }

    private fun errorDeRed(mensaje: String, reintentar: () -> Unit) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { reintentar() }
            .show()
    }

    private fun setCargando(cargando: Boolean) {
        progress.visibility = if (cargando) View.VISIBLE else View.GONE
        btnVincular.isEnabled = !cargando
        btnDesvincular.isEnabled = !cargando
    }

    private fun setMenuHabilitado(habilitado: Boolean) {
        topAppBar.menu.findItem(R.id.accion_editar_moto)?.isEnabled = habilitado
        topAppBar.menu.findItem(R.id.accion_eliminar_moto)?.isEnabled = habilitado
    }
}
