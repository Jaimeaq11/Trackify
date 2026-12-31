package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class CabeceraPerfilTest {

    @Test
    fun sinPaisSoloSaleElNombre() {
        assertEquals("Jaime · España", nombreYPais("Jaime", "España"))
        assertEquals("Jaime", nombreYPais("Jaime", null))
        assertEquals("Jaime", nombreYPais("Jaime", " "))
    }
}
