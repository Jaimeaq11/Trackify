package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.modelos.SitioOculto;
import com.jaime.trackifybackend.services.Trazada;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** El centro de la zona oculta no es la casa, pero la casa queda siempre bien dentro. */
class DesvioSitioTest {

    @Test
    void laCasaQuedaSiempreAlMenosA70PorCientoDelBorde() {
        double masLejos = 0;
        for (int i = 0; i < 1000; i++) {
            RecorteRuta.Zona z = Recorridos.actual(sitio(1500));
            double km = Trazada.distanciaKm(37.26, -6.94, z.latitud(), z.longitud());
            assertThat(1.5 - km).isGreaterThanOrEqualTo(1.5 * 0.7 - 0.002);
            masLejos = Math.max(masLejos, km);
        }
        assertThat(masLejos).as("sí que se desplaza").isGreaterThan(0.35);
    }

    @Test
    void alReducirSeSorteaOtroDesvioYSeGuardaElDeLaMaxima() {
        SitioOculto s = sitio(3000);
        double norte = s.getDesvioNorte();

        SitiosOcultosService.ponerDistancia(s, 500);

        // Si fuera el mismo en proporción, los dos centros quedarían en línea con la casa
        assertThat(s.getDesvioNorte()).isNotCloseTo(norte, within(1e-9));
        assertThat(s.getDesvioMaximaNorte()).isEqualTo(norte);
        assertThat(s.getDistanciaMaximaM()).isEqualTo(3000);
    }

    private static SitioOculto sitio(int metros) {
        SitioOculto s = new SitioOculto();
        s.setLatitud(37.26);
        s.setLongitud(-6.94);
        SitiosOcultosService.ponerDistancia(s, metros);
        return s;
    }
}
