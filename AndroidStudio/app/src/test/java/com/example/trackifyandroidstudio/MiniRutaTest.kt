package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniRutaTest {

    private fun estado(
        grabando: Boolean = false, pendiente: Boolean = false, subiendo: Boolean = false,
        enPausa: Boolean = false, enGrabar: Boolean = false
    ) = estadoMiniRuta(grabando, pendiente, subiendo, enPausa, enGrabar)

    @Test fun sinRutaNoSale() = assertNull(estado())

    @Test fun enLaPestanaGrabarNoSale() = assertNull(estado(grabando = true, enGrabar = true))

    @Test fun grabandoEnOtraPestana() = assertEquals(EstadoMiniRuta.GRABANDO, estado(grabando = true))

    @Test fun enUnaParada() = assertEquals(EstadoMiniRuta.EN_PAUSA, estado(grabando = true, enPausa = true))

    @Test fun rutaSinGuardar() = assertEquals(EstadoMiniRuta.SIN_GUARDAR, estado(pendiente = true))

    @Test fun subiendoMandaSobrePendiente() =
        assertEquals(EstadoMiniRuta.GUARDANDO, estado(pendiente = true, subiendo = true))

    @Test fun seAbreEnGrabarSoloConUnaRutaSinTerminar() {
        assertFalse(abrirEnGrabar(grabando = false, pendiente = false, subiendo = false))
        assertTrue(abrirEnGrabar(grabando = true, pendiente = false, subiendo = false))
        assertTrue(abrirEnGrabar(grabando = false, pendiente = true, subiendo = false))
        assertTrue(abrirEnGrabar(grabando = false, pendiente = false, subiendo = true))
    }
}
