package com.example.trackifyandroidstudio

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout

/** Una tarjeta: relleno suave de esquinas redondas. Recorta lo de dentro para que el toque no se salga. */
class Tarjeta @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {
    init {
        setBackgroundResource(R.drawable.bg_tarjeta)
        clipToOutline = true
    }
}
