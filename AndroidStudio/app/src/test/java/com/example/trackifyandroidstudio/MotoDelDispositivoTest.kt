package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Una ruta recién guardada con el dispositivo no puede perder su moto al editarla. */
class MotoDelDispositivoTest {

    private val motos = listOf(
        MotoResponse(1, "Yamaha", "MT-07", nombre = "Yamaha MT-07"),
        MotoResponse(2, "Honda", "CB500F", nombre = "La Negra", dispositivoSerie = "B4786C")
    )

    private fun ruta(serie: String?, moto: Long? = null) = RutaResponse(
        7, "Berrocal", "", "2026-12-28", null, null, 20.0, 1200, 100.0, 40.0, motoId = moto, dispositivoSerie = serie
    )

    @Test
    fun suMotoEsLaQueLlevaElDispositivo() {
        val completa = ruta("b4786c").conSuMoto(motos)
        assertEquals(2L, completa.motoId)
        assertEquals("La Negra", completa.motoNombre)
    }

    @Test
    fun siNoSeSabeSeQuedaComoEsta() {
        assertNull(ruta("FFFFFF").conSuMoto(motos).motoId)
        assertNull(ruta(null).conSuMoto(motos).motoId) // con el móvil y sin moto
        val conMoto = ruta("B4786C", moto = 1)
        assertSame(conMoto, conMoto.conSuMoto(motos)) // la que ya dice el servidor manda
    }
}
