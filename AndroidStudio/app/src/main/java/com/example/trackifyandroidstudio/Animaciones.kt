package com.example.trackifyandroidstudio

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.NestedScrollView

/**
 * Microanimaciones de la app: cortas, solo cuando pasa algo y nunca en bucle
 * (salvo el latido del punto de grabación, que se para al salir de la pantalla).
 * Todas van con ViewPropertyAnimator/ValueAnimator, así que respetan la opción
 * de "quitar animaciones" del sistema sin hacer nada más.
 */
object Animaciones {

    private val desacelerar = DecelerateInterpolator(2f)

    private fun View.dp(valor: Float) = valor * resources.displayMetrics.density

    /** Las vistas aparecen subiendo un poco, una detrás de otra. */
    fun entradaEscalonada(vistas: List<View>, retrasoInicial: Long = 0L, paso: Long = 45L) {
        vistas.filter { it.visibility == View.VISIBLE }.forEachIndexed { i, vista ->
            vista.alpha = 0f
            vista.translationY = vista.dp(14f)
            vista.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(retrasoInicial + i * paso)
                .setDuration(320L)
                .setInterpolator(desacelerar)
                .start()
        }
    }

    /**
     * Entrada del contenido de una pantalla: busca el primer scroll del layout
     * y escalona los bloques que tiene dentro.
     */
    fun entradaContenido(activity: Activity) {
        val raiz = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val scroll = buscarScroll(raiz) ?: return
        val contenido = scroll.getChildAt(0) as? ViewGroup ?: return
        entradaEscalonada((0 until contenido.childCount).map { contenido.getChildAt(it) }, retrasoInicial = 60L)
    }

    private fun buscarScroll(grupo: ViewGroup): ViewGroup? {
        for (i in 0 until grupo.childCount) {
            val hijo = grupo.getChildAt(i)
            if (hijo is NestedScrollView || hijo is ScrollView) return hijo as ViewGroup
            if (hijo is ViewGroup) buscarScroll(hijo)?.let { return it }
        }
        return null
    }

    /**
     * Muestra u oculta una vista. Al aparecer hace un fundido corto; al ocultarse
     * desaparece al momento para que no se solape con la que ocupa su sitio.
     */
    fun mostrar(vista: View, visible: Boolean) {
        if (!visible) {
            vista.animate().cancel()
            vista.visibility = View.GONE
            return
        }
        if (vista.visibility == View.VISIBLE) return
        vista.alpha = 0f
        vista.translationY = vista.dp(6f)
        vista.visibility = View.VISIBLE
        vista.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(0L)
            .setDuration(200L)
            .setInterpolator(desacelerar)
            .start()
    }

    /** Al pulsar, la vista se encoge un pelo y vuelve al soltar (el clic sigue funcionando igual). */
    @SuppressLint("ClickableViewAccessibility")
    fun efectoPulsacion(vista: View, escala: Float = 0.97f) {
        vista.setOnTouchListener { v, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(escala).scaleY(escala).setStartDelay(0L).setDuration(90L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setStartDelay(0L).setDuration(160L).setInterpolator(desacelerar).start()
            }
            false
        }
    }

    /**
     * El número cuenta desde 0 (o desde el valor anterior) hasta el nuevo.
     * Si el valor no ha cambiado no hace nada, para no repetir la animación cada vez.
     */
    fun contar(texto: TextView, objetivo: Double, formato: (Double) -> String) {
        val anterior = texto.getTag(R.id.anim_valor_contador) as? Double
        if (anterior == objetivo) {
            texto.text = formato(objetivo)
            return
        }
        texto.setTag(R.id.anim_valor_contador, objetivo)
        ValueAnimator.ofFloat((anterior ?: 0.0).toFloat(), objetivo.toFloat()).apply {
            duration = 750L
            interpolator = desacelerar
            addUpdateListener { texto.text = formato((it.animatedValue as Float).toDouble()) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    texto.text = formato(objetivo) // valor exacto al final, sin redondeos del float
                }
            })
            start()
        }
    }

    /** Latido suave (el punto de "grabando"). Se para con activo = false. */
    fun latido(vista: View, activo: Boolean) {
        val actual = vista.getTag(R.id.anim_latido) as? ObjectAnimator
        if (activo) {
            if (actual?.isStarted == true) return
            vista.alpha = 1f
            val animador = ObjectAnimator.ofFloat(vista, View.ALPHA, 1f, 0.25f).apply {
                duration = 750L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
            vista.setTag(R.id.anim_latido, animador)
        } else {
            actual?.cancel()
            vista.setTag(R.id.anim_latido, null)
            vista.alpha = 1f
        }
    }

    /** Paso entre páginas del onboarding: la página se desplaza a medias y se funde. */
    val transicionPaginas = androidx.viewpager2.widget.ViewPager2.PageTransformer { pagina, posicion ->
        val distancia = kotlin.math.abs(posicion).coerceAtMost(1f)
        pagina.alpha = 1f - distancia
        pagina.translationX = -posicion * pagina.width * 0.5f
    }
}
