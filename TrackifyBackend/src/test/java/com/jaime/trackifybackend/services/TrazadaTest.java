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
        assertEquals("37.12346,-6.50000,12;37.20000,-6.60000,41",
                Trazada.de(List.of(new Punto(37.123456, -6.5, 12.3), new Punto(0, 0, 60), new Punto(37.2, -6.6, 41.2))));
    }

    @Test
    void unaRutaLargaSeReduceSinPerderLosExtremosNiLaMayorInclinacion() {
        List<Punto> puntos = new ArrayList<>();
        for (int i = 0; i < 1000; i++) puntos.add(new Punto(37 + i / 1000.0, -6, i == 503 ? 47 : 5));

        String[] trazada = Trazada.de(puntos).split(";");

        assertEquals(Trazada.MAX_PUNTOS, trazada.length);
        assertEquals("37.00000,-6.00000,5", trazada[0]);
        assertEquals("37.99900,-6.00000,5", trazada[trazada.length - 1]);
        assertTrue(String.join(";", trazada).contains(",47"));
    }
}
