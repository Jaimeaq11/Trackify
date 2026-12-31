package com.example.trackifyandroidstudio

import android.app.Activity
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.radiobutton.MaterialRadioButton

/** Denunciar una publicación o a una persona: por qué y, si se quiere, algo más. [crear] pone contra qué va. */
class HojaDenuncia(
    private val pantalla: Activity,
    private val titulo: String,
    private val crear: (MotivoDenuncia, String?) -> NuevaDenuncia,
    private val alEnviar: () -> Unit
) {
    private val hoja = BottomSheetDialog(pantalla)
    private val vista = pantalla.layoutInflater.inflate(R.layout.hoja_denuncia, null)
    private val motivos: RadioGroup = vista.findViewById(R.id.motivosDenuncia)
    private val tvError: TextView = vista.findViewById(R.id.tvErrorDenuncia)
    private val btnEnviar: MaterialButton = vista.findViewById(R.id.btnEnviarDenuncia)

    fun abrir() {
        vista.findViewById<TextView>(R.id.tvTituloDenuncia).text = titulo
        val alto = (48 * pantalla.resources.displayMetrics.density).toInt()
        MotivoDenuncia.values().forEach { motivo ->
            motivos.addView(MaterialRadioButton(pantalla).apply {
                id = motivo.ordinal + 1 // el 0 no vale como id
                text = motivo.texto
                minHeight = alto
                setTextAppearance(R.style.TextAppearance_Trackify_BodyLarge)
            }, RadioGroup.LayoutParams(RadioGroup.LayoutParams.MATCH_PARENT, RadioGroup.LayoutParams.WRAP_CONTENT))
        }
        motivos.setOnCheckedChangeListener { _, _ -> tvError.isVisible = false }
        btnEnviar.setOnClickListener { enviar() }
        hoja.setContentView(vista)
        hoja.behavior.skipCollapsed = true
        hoja.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        hoja.show()
    }

    private fun enviar() {
        val motivo = MotivoDenuncia.values().getOrNull(motivos.checkedRadioButtonId - 1)
            ?: return decirError("Elige un motivo")
        val comentario = vista.findViewById<EditText>(R.id.etComentarioDenuncia).text.toString().trim().ifEmpty { null }
        enviando(true)
        RetrofitClient.comunidad.denunciar(crear(motivo, comentario)).responder(pantalla, alFallar = {
            enviando(false)
            decirError(it)
        }) {
            hoja.dismiss()
            alEnviar()
        }
    }

    private fun enviando(si: Boolean) {
        btnEnviar.isEnabled = !si
        btnEnviar.text = if (si) "Enviando…" else "Enviar denuncia"
    }

    private fun decirError(texto: String) {
        tvError.text = texto
        tvError.isVisible = true
    }
}
