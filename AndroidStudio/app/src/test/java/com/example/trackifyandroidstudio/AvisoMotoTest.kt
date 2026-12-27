package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class AvisoMotoTest {

    @Test
    fun soloSiNoTieneNingunaMotoYNoLoHaCerrado() {
        assertTrue(AvisoMoto.saleEnRuta(null, emptyList(), cerrado = false))
        assertFalse(AvisoMoto.saleEnRuta(null, emptyList(), cerrado = true))
        assertFalse(AvisoMoto.saleEnRuta(null, listOf(3), cerrado = false))
        assertFalse(AvisoMoto.saleEnRuta(3, emptyList(), cerrado = false))
        assertFalse(AvisoMoto.saleEnRuta(null, null, cerrado = false))
    }

    @Test
    fun laNotificacionVaAlDiaSiguientePorLaTarde() {
        assertEquals(Duration.ofHours(24), AvisoMoto.espera(LocalDateTime.of(2026, 12, 27, 18, 0)))
        assertEquals(Duration.ofMinutes(18 * 60 + 1), AvisoMoto.espera(LocalDateTime.of(2026, 12, 31, 23, 59)))
    }

    @Test
    fun deNocheNoSeManda() {
        assertTrue(AvisoMoto.esBuenaHora(LocalDateTime.of(2026, 12, 28, 18, 5)))
        assertFalse(AvisoMoto.esBuenaHora(LocalDateTime.of(2026, 12, 28, 23, 0)))
        assertFalse(AvisoMoto.esBuenaHora(LocalDateTime.of(2026, 12, 28, 3, 0)))
    }
}
