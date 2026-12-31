package com.example.trackifyandroidstudio

import android.content.Context
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatTextView

/**
 * El título de un perfil: encoge hasta caber en una línea, para que un @usuario de 20 letras no se corte.
 * El autosize de Android no vale aquí: con el candado pegado al nombre, mediría con el ancho del texto anterior.
 */
class TituloQueCabe @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatTextView(context, attrs) {

    private var maximoSp = 32

    fun poner(titulo: String, tamanoSp: Int) {
        maximoSp = tamanoSp
        text = titulo
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val libre = MeasureSpec.getSize(widthMeasureSpec) - compoundPaddingLeft - compoundPaddingRight
            val pincel = TextPaint(paint)
            val tamano = (maximoSp downTo MINIMO_SP).map { enPixeles(it) }.firstOrNull {
                pincel.textSize = it
                pincel.measureText(text.toString()) <= libre
            } ?: enPixeles(MINIMO_SP)
            if (tamano != textSize) setTextSize(TypedValue.COMPLEX_UNIT_PX, tamano)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun enPixeles(sp: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), resources.displayMetrics)

    private companion object {
        /** Algo menos de 14: con la letra al 130 % y el candado, 20 letras no caben a 14 en un móvil estrecho. */
        const val MINIMO_SP = 12
    }
}
