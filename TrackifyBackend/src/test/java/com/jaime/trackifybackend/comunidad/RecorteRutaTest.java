package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lo que ven los demás de un recorrido. Los puntos van hacia el norte, uno cada unos 111 m (0,001°). */
class RecorteRutaTest {

    private static final double CASA = 37.0, LON = -6.5;
    private static final List<Zona> EN_CASA = List.of(new Zona(CASA, LON, 1.5));

    @Test
    void sinSitiosSaleEntera() {
        String trazada = RecorteRuta.de(tramo(0, 100), List.of());

        assertThat(trazada).startsWith("37.00000,-6.50000,").contains("37.10000,-6.50000,").doesNotContain(";;");
    }

    @Test
    void ocultaSalidaYLlegadaDeUnaRutaCircular() {
        List<Punto> ida = tramo(0, 100);
        List<Punto> ruta = new ArrayList<>(ida);
        ruta.addAll(ida.reversed());

        String trazada = RecorteRuta.de(ruta, EN_CASA);

        assertThat(trazada).startsWith("37.014").contains("37.10000");
        assertThat(trazada.substring(trazada.lastIndexOf(';') + 1)).startsWith("37.014");
    }

    @Test
    void acabarEnUnBarSeVe() {
        String trazada = RecorteRuta.de(tramo(0, 100), EN_CASA);

        assertThat(trazada).startsWith("37.014").endsWith("37.10000,-6.50000,0");
    }

    @Test
    void pasarPorCasaAMitadCortaLaLinea() {
        String trazada = RecorteRuta.de(tramo(-50, 50), EN_CASA);

        assertThat(trazada.split(";;")).hasSize(2);
        ningunoDentro(trazada, EN_CASA);
    }

    @Test
    void conMenosDeDosKmVisiblesNoHayMapa() {
        assertThat(RecorteRuta.de(tramo(0, 30), EN_CASA)).isEmpty(); // se verían 1,8 km
        assertThat(RecorteRuta.de(tramo(0, 34), EN_CASA)).isNotEmpty(); // 2,2 km
    }

    @Test
    void lasDosPartesVisiblesSumanParaLosDosKm() {
        // 1,3 km a cada lado de casa: el hueco no cuenta, pero juntas pasan de 2
        assertThat(RecorteRuta.de(tramo(-26, 26), EN_CASA)).contains(";;");
        assertThat(RecorteRuta.de(tramo(-20, 20), EN_CASA)).isEmpty();
    }

    @Test
    void sinGpsNoHayMapa() {
        assertThat(RecorteRuta.de(List.of(), EN_CASA)).isEmpty();
        assertThat(RecorteRuta.de(List.of(new Punto(0, 0, 0), new Punto(0, 0, 0)), List.of())).isEmpty();
    }

    @Test
    void nuncaLlevaInclinacion() {
        for (String punto : RecorteRuta.de(tramo(0, 100), EN_CASA).split(";+")) assertThat(punto).endsWith(",0");
    }

    @Test
    void ningunPuntoVisibleCaeEnUnaZona() {
        // Ruta larga, más de 300 puntos: al reducirla tampoco puede colarse ninguno
        List<Zona> zonas = List.of(new Zona(CASA, LON, 1.5), new Zona(37.3, LON, 0.5), new Zona(37.6, LON, 3));

        String trazada = RecorteRuta.de(tramo(0, 1000), zonas);

        assertThat(trazada.split(";+").length).isBetween(290, 310);
        assertThat(trazada.split(";;")).hasSize(3);
        ningunoDentro(trazada, zonas);
    }

    private static void ningunoDentro(String trazada, List<Zona> zonas) {
        for (String punto : trazada.split(";+")) {
            String[] p = punto.split(",");
            for (Zona z : zonas) {
                assertThat(Trazada.distanciaKm(Double.parseDouble(p[0]), Double.parseDouble(p[1]), z.latitud(), z.longitud()))
                        .isGreaterThan(z.distanciaKm() - 0.002); // el redondeo a 5 decimales
            }
        }
    }

    private static List<Punto> tramo(int desde, int hasta) {
        List<Punto> puntos = new ArrayList<>();
        for (int i = desde; i <= hasta; i++) puntos.add(new Punto(CASA + i * 0.001, LON, 35));
        return puntos;
    }
}
