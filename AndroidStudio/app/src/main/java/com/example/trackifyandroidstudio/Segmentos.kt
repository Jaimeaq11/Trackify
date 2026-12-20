package com.example.trackifyandroidstudio

import android.content.Context
import android.util.AttributeSet
import androidx.core.view.children
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.shape.ShapeAppearanceModel

/** Selector de opciones en una píldora. Material deja rectos los lados de dentro; aquí la elegida va redonda entera. */
class Segmentos @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    MaterialButtonToggleGroup(context, attrs) {

    private val redondo = ShapeAppearanceModel().withCornerSize(24 * resources.displayMetrics.density)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec) // aquí Material rehace las esquinas
        children.filterIsInstance<MaterialButton>().forEach { it.shapeAppearanceModel = redondo }
    }
}
