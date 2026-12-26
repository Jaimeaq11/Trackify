package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class CalibradosTest {

    @Test
    fun soloCuentaComoCalibradoAlTerminarElPaso2() {
        val trasPaso1 = Calibrados.tras("CAL_OK_1", "A1B2C3", emptySet())
        assertEquals(emptySet<String>(), trasPaso1)
        assertEquals(setOf("A1B2C3"), Calibrados.tras("CAL_OK_2", "a1b2c3", trasPaso1))
    }

    @Test
    fun repetirElPaso1YDejarloAMediasLoDejaSinCalibrar() {
        val aMedias = Calibrados.tras("CAL_OK_1", "A1B2C3", setOf("A1B2C3", "FFFFFF"))
        assertEquals(setOf("FFFFFF"), aMedias)
        assertEquals(setOf("FFFFFF"), Calibrados.tras("CAL_ERR_2", "A1B2C3", aMedias))
    }
}
