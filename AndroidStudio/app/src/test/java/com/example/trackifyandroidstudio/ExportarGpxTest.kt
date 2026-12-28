package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.time.ZoneId
import javax.xml.parsers.DocumentBuilderFactory

class ExportarGpxTest {

    private val madrid = ZoneId.of("Europe/Madrid")

    private fun punto(i: Int, hora: String? = "10:15:30", lado: String? = null) =
        PuntoResponse(37 + i / 1000.0, -6.5, 72.0, 25.5, lado, hora)

    private val sinGps = PuntoResponse(0.0, 0.0, 0.0, 0.0, null, "10:15:32")

    private fun gpx(puntos: List<PuntoResponse>, nombre: String = "Ruta", fecha: String = "2026-12-21"): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(gpxDe(nombre, fecha, puntos, madrid).byteInputStream())

    private fun Document.todos(etiqueta: String): List<Element> =
        getElementsByTagName(etiqueta).let { lista -> (0 until lista.length).map { lista.item(it) as Element } }

    private fun Document.textos(etiqueta: String) = todos(etiqueta).map { it.textContent }

    @Test
    fun cadaPuntoLlevaSuPosicionYSuVelocidadEnMetrosPorSegundo() {
        val doc = gpx(listOf(punto(0), punto(1)))
        assertEquals(listOf("37.000000", "37.001000"), doc.todos("trkpt").map { it.getAttribute("lat") })
        assertEquals("-6.500000", doc.todos("trkpt")[0].getAttribute("lon"))
        assertEquals("20.0", doc.textos("gpxtpx:speed")[0])
    }

    @Test
    fun laInclinacionVaConSuLadoSiSeSabe() {
        val doc = gpx(listOf(punto(0, lado = "IZQUIERDA"), punto(1)))
        assertEquals(listOf("25.5", "25.5"), doc.textos("trackify:inclinacion"))
        assertEquals(listOf("IZQUIERDA"), doc.textos("trackify:lado"))
    }

    @Test
    fun laHoraVaEnUtc() {
        assertEquals(listOf("2026-12-21T09:15:30Z"), gpx(listOf(punto(0))).textos("time"))
        assertEquals(listOf("2026-07-21T08:15:30Z"), gpx(listOf(punto(0)), fecha = "2026-07-21").textos("time"))
    }

    @Test
    fun pasadaLaMedianocheEsElDiaSiguiente() {
        val doc = gpx(listOf(punto(0, "23:59:58"), punto(1, "00:00:00"), punto(2, "00:00:02")))
        assertEquals(listOf("2026-12-21T22:59:58Z", "2026-12-21T23:00:00Z", "2026-12-21T23:00:02Z"), doc.textos("time"))
        assertEquals("2026-12-22T01:00:00Z", gpx(listOf(punto(0, "23:59:58"), punto(1, "02:00:00"))).textos("time")[1])
    }

    @Test
    fun laMedianocheCuentaAunqueCaigaEnUnHuecoSinGps() {
        val doc = gpx(listOf(punto(0, "22:00:00"), sinGps.copy(hora = "23:59:00"), sinGps.copy(hora = "00:01:00"), punto(1, "22:30:00")))
        assertEquals("2026-12-22T21:30:00Z", doc.textos("time")[1])
    }

    @Test
    fun sinHoraOSinFechaValidaNoSeInventa() {
        assertTrue(gpx(listOf(punto(0, null))).textos("time").isEmpty())
        assertTrue(gpx(listOf(punto(0)), fecha = "ayer").textos("time").isEmpty())
    }

    @Test
    fun unHuecoSinGpsParteElRecorrido() {
        val doc = gpx(listOf(punto(0), punto(1), sinGps, punto(2)))
        assertEquals(listOf(2, 1), doc.todos("trkseg").map { it.getElementsByTagName("trkpt").length })
    }

    @Test
    fun unNombreConSimbolosNoRompeElArchivo() {
        assertEquals("Curvas & <\"café\">", gpx(listOf(punto(0)), nombre = "Curvas & <\"café\">\u0001").textos("name")[0])
    }

    @Test
    fun elArchivoSeLlamaComoLaRuta() {
        assertEquals("subida-a-berrocal-2026-12-21", nombreArchivo("¡Subida a Berrocal!", "2026-12-21"))
        assertEquals("rincon-del-nino-2026-12-21", nombreArchivo("Rincón del Niño", "2026-12-21"))
        assertEquals("ruta-2026-12-21", nombreArchivo("🏍️", "2026-12-21"))
        assertFalse(nombreArchivo("a/../b", "2026-12-21").contains('/'))
    }

    @Test
    fun laTrazadaDeLaImagenSeCortaDondeNoHuboGps() {
        val trazada = trazadaDe(listOf(punto(0), punto(1), sinGps, punto(2), punto(3)))
        assertEquals(listOf(false, false, true, false), trazada.map { it.corte })
        assertEquals(25.5, trazada[0].inclinacion, 0.0)
    }
}
