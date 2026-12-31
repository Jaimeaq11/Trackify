package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** El círculo que tapa la salida y la llegada no tiene la puerta en el centro, pero la tapa siempre. */
class DesvioPuntasTest {

    private static final double LAT = 37.26, LON = -6.94, KM_POR_GRADO = 111.195;
    private static final DesvioPuntas DESVIO = new DesvioPuntas("clave de prueba");

    @Test
    void tapaSiempreLos200MetrosDeAlrededorYElCentroNuncaEsLaPuerta() {
        Random azar = new Random(1);
        for (int i = 0; i < 3000; i++) {
            Punto puerta = new Punto(azar.nextDouble(-65, 65), azar.nextDouble(-179, 179), 0);
            Zona z = DESVIO.circulo(azar.nextLong(1, 1000), puerta);

            assertThat(Trazada.distanciaKm(z.latitud(), z.longitud(), puerta.latitud(), puerta.longitud())).isBetween(0.0749, 0.1301);
            for (int j = 0; j < 20; j++) {
                Punto cerca = a(puerta, 0.2, azar.nextDouble(2 * Math.PI));
                assertThat(z.contiene(cerca)).isTrue();
            }
        }
    }

    @Test
    void enElMismoSitioSiempreEsIgualYCambiaConElDuenioYConLaClave() {
        Punto puerta = new Punto(LAT, LON, 0);
        Zona z = DESVIO.circulo(7L, puerta);

        assertThat(new DesvioPuntas("clave de prueba").circulo(7L, puerta)).isEqualTo(z);
        assertThat(DESVIO.circulo(8L, puerta)).isNotEqualTo(z);
        assertThat(new DesvioPuntas("otra").circulo(7L, puerta)).isNotEqualTo(z);

        // El GPS nunca da la puerta exacta: el desvío es el mismo, así que con muchas rutas no se promedia
        Zona alLado = DESVIO.circulo(7L, a(puerta, 0.01, 1));
        assertThat(Trazada.distanciaKm(z.latitud(), z.longitud(), alLado.latitud(), alLado.longitud())).isBetween(0.0099, 0.0101);
    }

    @Test
    void unSitioOcultoDe500MetrosNoLoDelataElCirculoDeLaPuerta() {
        // Lo más lejos que puede quedar la casa del centro de su sitio, que es el 30 % del radio
        Punto puerta = new Punto(LAT, LON, 0);
        List<Punto> ruta = rutaCircular(puerta);
        Random azar = new Random(2);
        for (int i = 0; i < 200; i++) {
            Punto centro = a(puerta, 0.15, azar.nextDouble(2 * Math.PI));
            List<Zona> sitio = List.of(new Zona(centro.latitud(), centro.longitud(), 0.5));
            long id = i;

            String trazada = RecorteRuta.de(ruta, sitio, p -> DESVIO.circulo(id, p));

            assertThat(trazada).isNotEmpty().isEqualTo(RecorteRuta.de(ruta, sitio, p -> new Zona(p.latitud(), p.longitud(), 0)));
            nadaCercaDe(puerta, trazada);
        }
    }

    @Test
    void unaPuertaCercaDelBordeDeUnSitioSigueTapada() {
        // Un sitio mal puesto: la puerta queda dentro, pero a menos de 200 m del borde
        Punto puerta = new Punto(LAT, LON, 0);
        List<Punto> ruta = rutaCircular(puerta);
        Random azar = new Random(3);
        for (int i = 0; i < 200; i++) {
            Punto centro = a(puerta, azar.nextDouble(0.301, 0.5), azar.nextDouble(2 * Math.PI));
            long id = i;
            nadaCercaDe(puerta, RecorteRuta.de(ruta, List.of(new Zona(centro.latitud(), centro.longitud(), 0.5)), p -> DESVIO.circulo(id, p)));
        }
    }

    @Test
    void laLlegadaJuntoALaSalidaTambienQuedaTapadaEnElBordeDeUnSitio() {
        // En km desde el centro del sitio: la salida está 205 m dentro y la llegada, a 15 m de ella, solo 190.
        // Entre medias la ruta pasa rozando el sitio por fuera, a 195 m de la llegada
        Punto centro = new Punto(LAT, LON, 0);
        double[][] esquinas = {{0.295, 0}, {-3, 0}, {-3, 3}, {0.505, 3}, {0.505, -3}, {-3, -3}, {-3, -0.1}, {0.31, 0}};
        List<Punto> ruta = new ArrayList<>();
        for (int i = 1; i < esquinas.length; i++) {
            double[] de = esquinas[i - 1], hasta = esquinas[i];
            int pasos = (int) Math.ceil(Math.hypot(hasta[0] - de[0], hasta[1] - de[1]) / 0.01);
            for (int j = i == 1 ? 0 : 1; j <= pasos; j++) {
                ruta.add(lejos(centro, de[0] + (hasta[0] - de[0]) * j / pasos, de[1] + (hasta[1] - de[1]) * j / pasos));
            }
        }
        for (long duenio = 1; duenio <= 50; duenio++) {
            long id = duenio;
            String trazada = RecorteRuta.de(ruta, List.of(new Zona(LAT, LON, 0.5)), p -> DESVIO.circulo(id, p));
            assertThat(trazada).isNotEmpty();
            nadaCercaDe(ruta.getLast(), trazada);
        }
    }

    private static void nadaCercaDe(Punto puerta, String trazada) {
        for (String texto : trazada.split(";+")) {
            Punto p = punto(texto);
            assertThat(Trazada.distanciaKm(p.latitud(), p.longitud(), puerta.latitud(), puerta.longitud())).isGreaterThan(0.198); // el redondeo
        }
    }

    @Test
    void conUnaRutaCircularNoSeCalculaLaPuerta() {
        List<Punto> ruta = rutaCircular(new Punto(LAT, LON, 0));

        for (long duenio = 1; duenio <= 500; duenio++) {
            long id = duenio;
            String[] visibles = RecorteRuta.de(ruta, List.of(), p -> DESVIO.circulo(id, p)).split(";");
            for (double radio : new double[]{0.2, 0.35}) {
                for (Punto candidato : candidatos(punto(visibles[0]), punto(visibles[visibles.length - 1]), radio)) {
                    assertThat(Trazada.distanciaKm(candidato.latitud(), candidato.longitud(), LAT, LON)).isGreaterThan(0.05);
                }
            }
        }
    }

    /** Sale hacia el este y vuelve por el norte, un punto cada 10 m. */
    private static List<Punto> rutaCircular(Punto puerta) {
        List<Punto> ruta = new ArrayList<>();
        for (int i = 0; i <= 300; i++) ruta.add(lejos(puerta, i * 0.01, 0));
        for (int i = 1; i <= 300; i++) ruta.add(lejos(puerta, 3, i * 0.01));
        for (int i = 299; i >= 0; i--) ruta.add(lejos(puerta, i * 0.01, 3));
        for (int i = 299; i >= 0; i--) ruta.add(lejos(puerta, 0, i * 0.01));
        return ruta;
    }

    /** Los dos sitios que están a la misma distancia de los dos cortes. */
    private static List<Punto> candidatos(Punto a, Punto b, double radio) {
        double kmPorGradoEste = KM_POR_GRADO * Math.cos(Math.toRadians(LAT));
        double dx = (b.longitud() - a.longitud()) * kmPorGradoEste, dy = (b.latitud() - a.latitud()) * KM_POR_GRADO;
        double entreCortes = Math.hypot(dx, dy);
        if (entreCortes > 2 * radio) return List.of();
        double alto = Math.sqrt(radio * radio - entreCortes * entreCortes / 4) / entreCortes;
        return List.of(lejos(a, dx / 2 - dy * alto, dy / 2 + dx * alto), lejos(a, dx / 2 + dy * alto, dy / 2 - dx * alto));
    }

    private static Punto punto(String texto) {
        String[] p = texto.split(",");
        return new Punto(Double.parseDouble(p[0]), Double.parseDouble(p[1]), 0);
    }

    private static Punto a(Punto p, double km, double angulo) {
        return lejos(p, km * Math.sin(angulo), km * Math.cos(angulo));
    }

    private static Punto lejos(Punto p, double kmEste, double kmNorte) {
        return new Punto(p.latitud() + kmNorte / KM_POR_GRADO,
                p.longitud() + kmEste / (KM_POR_GRADO * Math.cos(Math.toRadians(p.latitud()))), 0);
    }
}
