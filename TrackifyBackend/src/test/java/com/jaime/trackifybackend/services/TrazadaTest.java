package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.services.Trazada.Punto;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrazadaTest {

    @Test
    void sinPuntosConGpsQuedaVacia() {
        assertEquals("", Trazada.de(List.of()));
        assertEquals("", Trazada.de(List.of(new Punto(0, 0, 20))));
    }

    @Test
    void unaRutaCortaConservaTodosSusPuntos() {
        assertEquals("37.12346,-6.50000,12;37.12400,-6.50000,41",
                Trazada.de(List.of(new Punto(37.123456, -6.5, 12.3), new Punto(37.124, -6.5, 41.2))));
    }

    @Test
    void seCortaDondeNoHuboGps() {
        assertEquals("37.12000,-6.50000,12;;37.12100,-6.50000,41",
                Trazada.de(List.of(new Punto(0, 0, 0), new Punto(37.12, -6.5, 12), new Punto(0, 0, 60), new Punto(37.121, -6.5, 41))));
    }

    @Test
    void seCortaEnUnSaltoImposible() {
        assertEquals("37.12000,-6.50000,12;;37.13000,-6.50000,41",
                Trazada.de(List.of(new Punto(37.12, -6.5, 12), new Punto(37.13, -6.5, 41))));
    }

    @Test
    void unaRutaLargaConservaLosDosLadosDelCorte() {
        List<Punto> puntos = new ArrayList<>();
        for (int i = 0; i < 1000; i++) puntos.add(i == 507 ? new Punto(0, 0, 0) : new Punto(37 + i / 10000.0, -6, 5));

        assertTrue(Trazada.de(puntos).contains("37.05060,-6.00000,5;;37.05080,-6.00000,5"));
    }

    @Test
    void unaRutaLargaSeReduceSinPerderLosExtremosNiLaMayorInclinacion() {
        List<Punto> puntos = new ArrayList<>();
        for (int i = 0; i < 1000; i++) puntos.add(new Punto(37 + i / 10000.0, -6, i == 503 ? 47 : 5));

        String[] trazada = Trazada.de(puntos).split(";");

        assertEquals(Trazada.MAX_PUNTOS, trazada.length);
        assertEquals("37.00000,-6.00000,5", trazada[0]);
        assertEquals("37.09990,-6.00000,5", trazada[trazada.length - 1]);
        assertTrue(String.join(";", trazada).contains(",47"));
    }
}
