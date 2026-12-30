package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Datos de la moto: uno por línea en el detalle y resumidos en la lista. */
class MotoFormatoTest {

    private val completa = MotoResponse(
        id = 1, marca = "Honda", modelo = "CBR600RR", apodo = "La Roja", anio = 2019,
        cilindrada = 600, color = "Rojo", potencia = 120.0, nombre = "La Roja"
    )

    @Test
    fun fichaConTodosLosDatos() {
        assertEquals(
            listOf(
                "Año" to "2019",
                "Cilindrada" to "600 cc",
                "Potencia" to "120 CV",
                "Color" to "Rojo"
            ),
            MotoFormato.datos(completa)
        )
    }

    @Test
    fun fichaSinLosDatosQueFaltan() {
        val basica = MotoResponse(id = 2, marca = "Yamaha", modelo = "MT-07", color = " ")
        assertEquals(emptyList<Pair<String, String>>(), MotoFormato.datos(basica))
    }

    @Test
    fun conApodoLaMarcaYElModeloVanDebajoDelTitulo() {
        assertEquals("Honda CBR600RR", MotoFormato.subtitulo(completa))
        assertEquals(null, MotoFormato.subtitulo(completa.copy(apodo = null)))
    }

    @Test
    fun resumenDeLaLista() {
        assertEquals("Honda CBR600RR", MotoFormato.resumen(completa))
        // Sin apodo, la marca y el modelo ya son el título: no se repiten
        assertEquals("2019, 600 cc", MotoFormato.resumen(completa.copy(apodo = null)))
        assertEquals("", MotoFormato.resumen(MotoResponse(id = 3, marca = "Yamaha", modelo = "MT-07")))
    }
}
