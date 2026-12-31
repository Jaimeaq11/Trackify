package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Lo que ven los demás de un recorrido. Los puntos van hacia el norte, uno cada unos 111 m (0,001°). */
class RecorteRutaTest {

    private static final double CASA = 37.0, LON = -6.5;
    private static final DesvioPuntas DESVIO = new DesvioPuntas("clave de prueba");
    private static final List<Zona> EN_CASA = List.of(new Zona(CASA, LON, 1.5));

    @Test
    void quitaAlMenos200MetrosDeCadaPunta() {
        assertThat(mapas(tramo(0, 100), List.of())).allSatisfy(trazada -> {
            tapaLaPunta(primera(trazada), CASA);
            tapaLaPunta(ultima(trazada), 37.1);
            assertThat(trazada).doesNotContain(";;");
        });
    }

    @Test
    void paradoEnLaPuertaConElGpsBailandoTambienLaTapa() {
        List<Punto> puerta = new ArrayList<>();
        for (int i = 0; i < 60; i++) puerta.add(new Punto(CASA + (i % 2) * 0.0003, LON, 0)); // 2 km de baile en 33 m
        List<Punto> salida = new ArrayList<>(puerta);
        salida.addAll(tramo(1, 100));

        assertThat(mapas(salida, List.of())).allSatisfy(t -> tapaLaPunta(primera(t), CASA));
        assertThat(mapas(salida.reversed(), List.of())).allSatisfy(t -> tapaLaPunta(ultima(t), CASA));
    }

    @Test
    void unPuntoLejosEnUnaPuntaNoDestapaLaPuerta() {
        List<Punto> ruta = new ArrayList<>(List.of(new Punto(37.5, LON, 0)));
        ruta.addAll(tramo(0, 100));

        assertThat(mapas(ruta, List.of())).allSatisfy(t -> tapaLaPunta(primera(t), CASA));
        assertThat(mapas(ruta.reversed(), List.of())).allSatisfy(t -> tapaLaPunta(ultima(t), CASA));
    }

    @Test
    void unPuntoMaloA300MetrosDeLaPuertaNoLaDestapa() {
        List<Punto> ruta = new ArrayList<>(List.of(new Punto(CASA, LON - 0.0034, 0)));
        for (int i = 0; i < 5; i++) ruta.add(new Punto(CASA, LON, 0));
        ruta.addAll(tramo(1, 100));

        assertThat(mapas(ruta, List.of())).allSatisfy(t -> tapaLaPunta(primera(t), CASA));
        assertThat(mapas(ruta.reversed(), List.of())).allSatisfy(t -> tapaLaPunta(ultima(t), CASA));
    }

    @Test
    void variosPuntosMalosSeguidosTampocoLaDestapan() {
        List<Punto> ruta = new ArrayList<>(List.of(new Punto(37.03, LON, 0), new Punto(37.033, LON, 0)));
        ruta.addAll(tramo(0, 100));

        assertThat(mapas(ruta, List.of())).allSatisfy(t -> tapaLaPunta(primera(t), CASA));
        assertThat(mapas(ruta.reversed(), List.of())).allSatisfy(t -> tapaLaPunta(ultima(t), CASA));
    }

    @Test
    void volverACasaAPorAlgoNoEnseniaLaPuerta() {
        List<Punto> ruta = new ArrayList<>(tramo(0, 10));
        ruta.addAll(tramo(0, 10).reversed());
        ruta.addAll(tramo(0, 100));

        for (List<Punto> r : List.of(ruta, ruta.reversed())) {
            assertThat(mapas(r, List.of())).allSatisfy(trazada -> {
                assertThat(trazada.split(";;")).hasSize(2);
                ningunoDentro(trazada, List.of(new Zona(CASA, LON, 0.2)));
            });
        }
    }

    @Test
    void idaYVueltaPorLaMismaCalleYSeguirPorDelanteDeCasa() {
        List<Punto> ruta = new ArrayList<>(tramo(0, 50));
        ruta.addAll(tramo(-50, 50).reversed());

        assertThat(mapas(ruta, List.of())).allSatisfy(trazada -> {
            String[] tramos = trazada.split(";;");
            assertThat(tramos).hasSize(2);
            tapaLaPunta(primera(tramos[0]), CASA);
            tapaLaPunta(ultima(tramos[0]), CASA);
            tapaLaPunta(primera(tramos[1]), CASA);
            tapaLaPunta(ultima(tramos[1]), 36.95);
            ningunoDentro(trazada, List.of(new Zona(CASA, LON, 0.2)));
        });
    }

    @Test
    void laLineaNoCruzaPorLaPuertaAunqueNoHayaPuntosDentro() {
        // Al volver, un hueco de 444 m sin puntos: no llega a ser un salto, y la recta pasaría por casa
        List<Punto> ruta = new ArrayList<>(tramo(0, 50));
        ruta.addAll(tramo(2, 50).reversed());
        ruta.addAll(tramo(-50, -2).reversed());

        for (List<Punto> r : List.of(ruta, ruta.reversed())) {
            assertThat(mapas(r, List.of())).allSatisfy(t -> assertThat(t.split(";;")).hasSize(2));
        }
    }

    @Test
    void unHuecoNadaMasSalirNoDestapaLaPuertaAlVolverAPasar() {
        // La puerta, 333 m sin puntos, media vuelta y otra vez por delante de casa
        List<Punto> ruta = new ArrayList<>(tramo(0, 0));
        ruta.addAll(tramo(3, 20));
        ruta.addAll(tramo(-60, 20).reversed());

        for (List<Punto> r : List.of(ruta, ruta.reversed())) {
            assertThat(mapas(r, List.of())).allSatisfy(trazada -> {
                assertThat(trazada).contains("37.01000,").contains("36.95000,");
                ningunoDentro(trazada, List.of(new Zona(CASA, LON, 0.2)));
            });
        }
    }

    @Test
    void unPuntoSueltoMuyLejosNoBorraMapaQueNoToca() {
        List<Punto> ruta = new ArrayList<>(List.of(new Punto(37.5, LON, 0)));
        ruta.addAll(tramo(0, 100));

        assertThat(de(ruta, List.of())).isEqualTo(de(tramo(0, 100), List.of()));
        assertThat(de(ruta.reversed(), List.of())).isEqualTo(de(tramo(0, 100).reversed(), List.of()));
    }

    @Test
    void laLineaTampocoCruzaUnSitioOculto() {
        // Los dos puntos quedan a 222 m del centro, fuera de la zona, y la recta entre ellos pasa por él
        List<Punto> ruta = new ArrayList<>(); // con 700 puntos a cada lado, el hueco queda lejos de las puntas
        for (int i = -700; i <= 0; i++) ruta.add(new Punto(CASA - 0.002 + i * 0.0002, LON, 0));
        for (int i = 0; i <= 700; i++) ruta.add(new Punto(CASA + 0.002 + i * 0.0002, LON, 0));

        assertThat(de(ruta, List.of())).doesNotContain(";;");
        assertThat(de(ruta, List.of(new Zona(CASA, LON, 0.2)))).contains(";;");
    }

    @Test
    void unaRutaCircularNormalSigueTeniendoMapa() {
        List<Punto> ruta = new ArrayList<>(); // vuelta de 2 km de radio que sale y acaba en casa
        for (int i = 0; i <= 360; i++) {
            double a = Math.toRadians(i);
            ruta.add(new Punto(CASA + 0.018 * (1 - Math.cos(a)), LON + 0.0225 * Math.sin(a), 0));
        }

        String trazada = de(ruta, List.of());

        assertThat(trazada).contains("37.03600,").doesNotContain(";;");
        assertThat(trazada.split(";").length).isGreaterThan(290);
        ningunoDentro(trazada, List.of(new Zona(CASA, LON, 0.2)));
    }

    @Test
    void losPuntosSinPosicionNoCuentanParaLos200Metros() {
        List<Punto> ruta = new ArrayList<>(List.of(new Punto(0, 0, 0), new Punto(CASA, LON, 0), new Punto(0, 0, 0)));
        ruta.addAll(tramo(1, 100));
        ruta.add(new Punto(0, 0, 0));

        assertThat(mapas(ruta, List.of())).allSatisfy(t -> {
            tapaLaPunta(primera(t), CASA);
            tapaLaPunta(ultima(t), 37.1);
        });
    }

    @Test
    void salirYVolverACasaTapaLasDosPuntas() {
        List<Punto> ruta = new ArrayList<>(tramo(0, 100));
        ruta.addAll(tramo(0, 100).reversed());

        assertThat(mapas(ruta, List.of())).allSatisfy(t -> {
            tapaLaPunta(primera(t), CASA);
            tapaLaPunta(ultima(t), CASA);
        });
    }

    @Test
    void unaRutaQueNoSeAlejaNoTieneMapa() {
        assertThat(de(tramo(0, 1), List.of())).isEmpty();
        // Aunque el GPS baile y sume más de 2 km
        List<Punto> parado = new ArrayList<>();
        for (int i = 0; i < 100; i++) parado.add(new Punto(CASA + (i % 2) * 0.001, LON, 0));
        assertThat(de(parado, List.of())).isEmpty();
        assertThat(de(List.of(), List.of())).isEmpty();
        assertThat(de(tramo(0, 0), List.of())).isEmpty();
    }

    @Test
    void ocultaSalidaYLlegadaDeUnaRutaCircular() {
        List<Punto> ida = tramo(0, 100);
        List<Punto> ruta = new ArrayList<>(ida);
        ruta.addAll(ida.reversed());

        String trazada = de(ruta, EN_CASA);

        assertThat(trazada).startsWith("37.014").contains("37.10000");
        assertThat(trazada.substring(trazada.lastIndexOf(';') + 1)).startsWith("37.014");
    }

    @Test
    void acabarEnUnBarSeVe() {
        String trazada = de(tramo(0, 100), EN_CASA);

        assertThat(trazada).startsWith("37.014");
        tapaLaPunta(ultima(trazada), 37.1);
    }

    @Test
    void pasarPorCasaAMitadCortaLaLinea() {
        String trazada = de(tramo(-50, 50), EN_CASA);

        assertThat(trazada.split(";;")).hasSize(2);
        ningunoDentro(trazada, EN_CASA);
    }

    @Test
    void conMenosDeDosKmVisiblesNoHayMapa() {
        assertThat(de(tramo(0, 30), EN_CASA)).isEmpty(); // se verían 1,6 km como mucho
        assertThat(de(tramo(0, 40), EN_CASA)).isNotEmpty(); // 2,3 km como poco
    }

    @Test
    void lasDosPartesVisiblesSumanParaLosDosKm() {
        // Entre 1,2 y 1,6 km a cada lado de casa: el hueco no cuenta, pero juntas pasan de 2
        assertThat(de(tramo(-30, 30), EN_CASA)).contains(";;");
        assertThat(de(tramo(-20, 20), EN_CASA)).isEmpty();
    }

    @Test
    void sinGpsNoHayMapa() {
        assertThat(de(List.of(), EN_CASA)).isEmpty();
        assertThat(de(List.of(new Punto(0, 0, 0), new Punto(0, 0, 0)), List.of())).isEmpty();
    }

    @Test
    void nuncaLlevaInclinacion() {
        for (String punto : de(tramo(0, 100), EN_CASA).split(";+")) assertThat(punto).endsWith(",0");
    }

    @Test
    void ningunPuntoVisibleCaeEnUnaZona() {
        // Ruta larga, más de 300 puntos: al reducirla tampoco puede colarse ninguno
        List<Zona> zonas = List.of(new Zona(CASA, LON, 1.5), new Zona(37.3, LON, 0.5), new Zona(37.6, LON, 3));

        String trazada = de(tramo(0, 1000), zonas);

        assertThat(trazada.split(";+").length).isBetween(290, 310);
        assertThat(trazada.split(";;")).hasSize(3);
        ningunoDentro(trazada, zonas);
    }

    @Test
    void puntosMalosQueSeMuevenYLuegoSaltanACasaNoLaDestapan() {
        List<Punto> ruta = new ArrayList<>();
        for (double lejos : new double[]{37.43, 37.4313, 37.4326}) ruta.add(new Punto(lejos, LON, 0));
        for (int i = 0; i < 5; i++) ruta.add(new Punto(CASA, LON, 0));
        ruta.addAll(tramo(1, 100));

        for (List<Punto> r : List.of(ruta, ruta.reversed())) {
            assertThat(mapas(r, List.of())).allSatisfy(t -> {
                assertThat(t).isNotEmpty();
                ningunoDentro(t, List.of(new Zona(CASA, LON, 0.2)));
            });
        }
    }

    @Test
    void unTunelLejosDeLasPuntasNoQuitaMasMapa() {
        // Un punto por segundo a 80 km/h: el hueco de 1 km empieza a los 50 min
        List<Punto> ruta = new ArrayList<>();
        for (int i = 0; i < 6000; i++) ruta.add(new Punto(CASA + i * 0.0002 + (i >= 3000 ? 0.009 : 0), LON, 0));

        assertThat(de(ruta, List.of()).split(";;")).hasSize(2)
                .satisfies(t -> assertThat(ultima(t[0])).isCloseTo(CASA + 2999 * 0.0002, within(0.00001)))
                .satisfies(t -> assertThat(primera(t[1])).isCloseTo(CASA + 3000 * 0.0002 + 0.009, within(0.00001)));
    }

    @Test
    void alReducirLaRutaLaLineaTampocoCruzaNada() {
        // La carretera rodea la zona a 10 m del borde. Con 11.000 puntos solo se dibuja uno de cada 400 m
        Zona zona = new Zona(37.5, LON, 0.5);
        double radio = 0.51 / 111.195;
        List<Punto> ruta = new ArrayList<>();
        for (int i = 0; i < 5000; i++) ruta.add(new Punto(CASA + i * (0.5 - radio) / 5000, LON, 0));
        for (int i = 0; i <= 150; i++) {
            double a = Math.PI * i / 150;
            ruta.add(new Punto(37.5 - radio * Math.cos(a), LON + radio * Math.sin(a) / Math.cos(Math.toRadians(37.5)), 0));
        }
        for (int i = 1; i <= 5000; i++) ruta.add(new Punto(37.5 + radio + i * 0.0001, LON, 0));

        String trazada = de(ruta, List.of(zona));

        assertThat(trazada).contains(";;");
        for (String tramo : trazada.split(";;")) {
            List<Punto> puntos = puntosDe(tramo);
            for (int i = 1; i < puntos.size(); i++) {
                assertThat(new Zona(zona.latitud(), zona.longitud(), 0.498).laCruza(puntos.get(i - 1), puntos.get(i))).isFalse();
            }
        }
    }

    @Test
    void conDemasiadosSaltosEnLaPuntaSePublicaSinMapa() {
        assertThat(de(conSaltos(20), List.of())).isNotEmpty();
        assertThat(de(conSaltos(40), List.of())).isEmpty();
    }

    @Test
    void elGpsSaltandoEntreLosMismosSitiosNoGastaElTope() {
        List<Punto> ruta = new ArrayList<>();
        for (int i = 0; i < 200; i++) ruta.add(new Punto(CASA + (i % 2) * 0.003, LON + (i % 5) * 0.00001, 0));
        ruta.addAll(tramo(0, 100));

        assertThat(de(ruta, List.of())).isNotEmpty();
    }

    /** Antes de salir, el GPS da puntos sueltos, cada uno a 1 km del anterior. */
    private static List<Punto> conSaltos(int cuantos) {
        List<Punto> ruta = new ArrayList<>();
        for (int i = cuantos; i > 0; i--) {
            ruta.add(new Punto(CASA - i * 0.02, LON, 0));
            ruta.add(new Punto(CASA - i * 0.02 + 0.0005, LON, 0));
        }
        ruta.addAll(tramo(0, 100));
        return ruta;
    }

    /** El mismo mapa para dueños distintos: a cada uno se le desplaza el círculo de una forma. */
    private static List<String> mapas(List<Punto> ruta, List<Zona> zonas) {
        return LongStream.rangeClosed(1, 30).mapToObj(duenio -> RecorteRuta.de(ruta, zonas, p -> DESVIO.circulo(duenio, p))).toList();
    }

    private static String de(List<Punto> ruta, List<Zona> zonas) {
        return RecorteRuta.de(ruta, zonas, p -> DESVIO.circulo(1L, p));
    }

    /** Oculta 200 m como poco, y no más de 480 y el punto siguiente. */
    private static void tapaLaPunta(double visible, double punta) {
        assertThat(Trazada.distanciaKm(visible, LON, punta, LON)).isBetween(0.2, 0.48 + 0.112);
    }

    private static double primera(String trazada) {
        return puntosDe(trazada).getFirst().latitud();
    }

    private static double ultima(String trazada) {
        return puntosDe(trazada).getLast().latitud();
    }

    private static List<Punto> puntosDe(String trazada) {
        return Arrays.stream(trazada.split(";+")).map(p -> p.split(","))
                .map(p -> new Punto(Double.parseDouble(p[0]), Double.parseDouble(p[1]), 0)).toList();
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
