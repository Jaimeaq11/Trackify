package com.example.trackifyandroidstudio

import com.example.trackifyandroidstudio.OnboardingActivity.Paso
import org.junit.Assert.assertEquals
import org.junit.Test

class PasosBienvenidaTest {

    @Test
    fun laComunidadVaEntreLaDescripcionYLosPermisos() =
        assertEquals(listOf(Paso.BIO, Paso.COMUNIDAD, Paso.PERMISOS), Paso.entries.takeLast(3))

    @Test
    fun elBotonDeLaComunidadDependeDeSiYaEstaDentro() {
        assertEquals("Elegir mi @usuario", Paso.COMUNIDAD.boton(enComunidad = false))
        assertEquals("Continuar", Paso.COMUNIDAD.boton(enComunidad = true))
    }

    @Test
    fun losDemasNoCambianPorEstarDentro() = listOf(true, false).forEach { dentro ->
        assertEquals("Continuar", Paso.NOMBRE.boton(dentro))
        assertEquals("Continuar", Paso.BIO.boton(dentro))
        assertEquals("Empezar", Paso.PERMISOS.boton(dentro))
    }
}
