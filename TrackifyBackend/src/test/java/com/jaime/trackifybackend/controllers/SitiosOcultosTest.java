package com.jaime.trackifybackend.controllers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sitios ocultos: qué se puede guardar y que nada de lo publicado quede destapado al cambiarlos. */
class SitiosOcultosTest extends ComunidadTestBase {

    @Test
    void laDistanciaVaDe500MetrosA3Km() throws Exception {
        Piloto p = miembro();
        for (int mala : new int[]{499, 3001}) {
            pedir(p, "POST", "/sitios-ocultos", "{\"nombre\": \"Casa\", \"latitud\": 37.0, \"longitud\": -6.5, \"distanciaM\": " + mala + "}")
                    .andExpect(status().isBadRequest());
        }
        pedir(p, "POST", "/sitios-ocultos", "{\"latitud\": 37.0, \"longitud\": -6.5}").andExpect(status().isOk())
                .andExpect(jsonPath("$.distanciaM").value(1500)).andExpect(jsonPath("$.nombre").value("Casa"));
        pedir(p, "POST", "/sitios-ocultos", "{\"latitud\": 0, \"longitud\": 0}").andExpect(status().isBadRequest());
        pedir(p, "POST", "/sitios-ocultos", "{\"latitud\": 95, \"longitud\": 0}").andExpect(status().isBadRequest());
        pedir(p, "POST", "/sitios-ocultos", "{\"nombre\": \"Casa\"}").andExpect(status().isBadRequest());
    }

    @Test
    void soloLosVeYLosTocaSuDuenioYSinElDesvio() throws Exception {
        Piloto p = miembro(), otro = miembro();
        long id = sitio(p, CASA, 1500);

        assertThat(leer(p, "/sitios-ocultos")).doesNotContainIgnoringCase("desvio");
        pedir(p, "GET", "/sitios-ocultos").andExpect(jsonPath("$", hasSize(1)));
        pedir(otro, "GET", "/sitios-ocultos").andExpect(jsonPath("$", hasSize(0)));
        pedir(otro, "PUT", "/sitios-ocultos/" + id, "{\"nombre\": \"x\", \"latitud\": 37.0, \"longitud\": -6.5, \"distanciaM\": 500}").andExpect(status().isNotFound());
        pedir(otro, "DELETE", "/sitios-ocultos/" + id).andExpect(status().isNotFound());
    }

    @Test
    void anadirUnSitioRecalculaLoPublicado() throws Exception {
        Piloto p = miembro();
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        assertThat(latitudes(trazada(p, pub)).getFirst()).as("sin los primeros 200 m").isBetween(CASA + 0.002, CASA + 0.006);

        sitio(p, CASA, 1500);

        // El centro se mueve hasta 450 m, así que se tapa entre 1.050 y 1.950 m
        assertThat(latitudes(trazada(p, pub)).getFirst()).isBetween(CASA + 0.009, CASA + 0.019);
        assertThat(latitudes(trazada(p, pub)).getLast()).as("lo del bar del final se ve casi todo").isBetween(CASA + 0.094, CASA + 0.098);
    }

    @Test
    void recalcularQuitaLasPuntasDeLoPublicadoConElMapaEntero() throws Exception {
        Piloto p = miembro();
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        jdbc.update("update publicacion set trazada = '37.00000,-6.50000,0;37.10000,-6.50000,0' where id = ?", pub);

        sitio(p, CASA + 1, 500); // lejos: solo hace que se recalcule

        assertThat(latitudes(trazada(p, pub)).getFirst()).isBetween(CASA + 0.002, CASA + 0.006);
        assertThat(latitudes(trazada(p, pub)).getLast()).isBetween(CASA + 0.094, CASA + 0.098);
    }

    @Test
    void ampliarRecalculaYReducirNo() throws Exception {
        Piloto p = miembro();
        long id = sitio(p, CASA, 1500);
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        double con1500 = latitudes(trazada(p, pub)).getFirst();

        cambiar(p, id, CASA, 3000);
        double con3000 = latitudes(trazada(p, pub)).getFirst();
        cambiar(p, id, CASA, 500);

        assertThat(con3000).isGreaterThan(con1500);
        assertThat(latitudes(trazada(p, pub)).getFirst()).isEqualTo(con3000);
        long nueva = publicar(p, rutaLarga(p, "Otra", 0, 100), false);
        assertThat(latitudes(trazada(p, nueva)).getFirst()).isLessThan(con1500);

        // Ampliar sin llegar al máximo de antes también vale para la que se publicó con 500 m
        cambiar(p, id, CASA, 1500);
        assertThat(latitudes(trazada(p, nueva)).getFirst()).isGreaterThanOrEqualTo(con1500);
    }

    @Test
    void ampliarUnPocoNoDestapaLoQueTapabaElCirculoDeAntes() throws Exception {
        // El desvío nuevo es al azar: varias veces, para que no pase por suerte
        for (int i = 0; i < 5; i++) {
            Piloto p = miembro();
            long id = sitio(p, CASA, 1500);
            jdbc.update("update sitio_oculto set desvio_norte = 0.3, desvio_este = 0, desvio_maxima_norte = 0.3, desvio_maxima_este = 0 where id = ?", id);
            long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
            double antes = latitudes(trazada(p, pub)).getFirst();

            cambiar(p, id, CASA, 1501);

            assertThat(latitudes(trazada(p, pub)).getFirst()).isGreaterThanOrEqualTo(antes);
        }
    }

    @Test
    void reducirTampocoDestapaAlRecalcularMasTarde() throws Exception {
        Piloto p = miembro();
        long id = sitio(p, CASA, 3000);
        cambiar(p, id, CASA, 2900);
        jdbc.update("update sitio_oculto set desvio_norte = 0.3, desvio_este = 0, desvio_maxima_norte = -0.3, desvio_maxima_este = 0 where id = ?", id);
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        double antes = latitudes(trazada(p, pub)).getFirst();

        cambiar(p, id, CASA, 500);
        sitio(p, CASA + 1, 500);

        assertThat(latitudes(trazada(p, pub)).getFirst()).isGreaterThanOrEqualTo(antes);
        pedir(p, "GET", "/sitios-ocultos").andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void borrarCasaViejaYAnadirOtraNoDestapaLaVieja() throws Exception {
        Piloto p = miembro();
        long vieja = sitio(p, CASA, 1500);
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        double antes = latitudes(trazada(p, pub)).getFirst();

        pedir(p, "DELETE", "/sitios-ocultos/" + vieja).andExpect(status().isNoContent());
        pedir(p, "GET", "/sitios-ocultos").andExpect(jsonPath("$", hasSize(0)));
        sitio(p, CASA + 0.1, 1500);

        assertThat(latitudes(trazada(p, pub)).getFirst()).isEqualTo(antes);
        assertThat(latitudes(trazada(p, pub)).getLast()).isLessThan(CASA + 0.0915);
    }

    @Test
    void moverLaCasaTampocoDestapaLaVieja() throws Exception {
        Piloto p = miembro();
        long id = sitio(p, CASA, 1500);
        long pub = publicar(p, rutaLarga(p, "Norte", 0, 100), false);
        double antes = latitudes(trazada(p, pub)).getFirst();

        cambiar(p, id, CASA + 0.1, 1500);

        pedir(p, "GET", "/sitios-ocultos").andExpect(jsonPath("$", hasSize(1)));
        assertThat(latitudes(trazada(p, pub)).getFirst()).isEqualTo(antes);
        assertThat(latitudes(trazada(p, pub)).getLast()).isLessThan(CASA + 0.0915);
    }

    @Test
    void unSitioBorradoSeOlvidaCuandoYaNoHayNadaPublicado() throws Exception {
        Piloto p = miembro();
        long id = sitio(p, CASA, 1500);
        long ruta = rutaLarga(p, "Norte", 0, 100);
        publicar(p, ruta, false);

        pedir(p, "DELETE", "/sitios-ocultos/" + id).andExpect(status().isNoContent());
        assertThat(guardados(p)).isEqualTo(1);
        pedir(p, "DELETE", "/rutas/" + ruta + "/publicacion").andExpect(status().isNoContent());
        assertThat(guardados(p)).isZero();

        long sinPublicar = sitio(p, CASA, 1500);
        pedir(p, "DELETE", "/sitios-ocultos/" + sinPublicar).andExpect(status().isNoContent());
        assertThat(guardados(p)).isZero();
    }

    private int guardados(Piloto p) {
        return jdbc.queryForObject("select count(*) from sitio_oculto where usuario_id = ?", Integer.class, idDe(p));
    }

    private void cambiar(Piloto p, long id, double latitud, int distancia) throws Exception {
        pedir(p, "PUT", "/sitios-ocultos/" + id, String.format(java.util.Locale.US,
                "{\"nombre\": \"Casa\", \"latitud\": %f, \"longitud\": %f, \"distanciaM\": %d}", latitud, LON, distancia)).andExpect(status().isOk());
    }
}
