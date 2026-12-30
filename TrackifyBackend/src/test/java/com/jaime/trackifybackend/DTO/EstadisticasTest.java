package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Origen;
import com.jaime.trackifybackend.models.Ruta;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Totales y récords del piloto que se enseñan en el perfil. */
class EstadisticasTest {

    private static Ruta ruta(String nombre, double km, long segundos, double inclinacion, double velocidad) {
        Ruta r = new Ruta();
        r.setNombre(nombre);
        r.setOrigen(Origen.DISPOSITIVO);
        r.setDistanciaKm(km);
        r.setDuracionSegundos(segundos);
        r.setInclinacionMaxima(inclinacion);
        r.setVelocidadMaxima(velocidad);
        return r;
    }

    @Test
    void sumaTotalesYEncuentraRecords() {
        Ruta corta = ruta("Corta", 10.5, 900, 30.0, 90.0);
        Ruta larga = ruta("Larga", 120.0, 7200, 25.0, 140.0);
        Ruta tumbada = ruta("Tumbada", 40.0, 2700, -48.0, 110.0); // tumbada a la izquierda

        Estadisticas stats = Estadisticas.de(List.of(corta, larga, tumbada));

        assertThat(stats.rutas()).isEqualTo(3);
        assertThat(stats.distanciaKm()).isCloseTo(170.5, within(0.001));
        assertThat(stats.segundos()).isEqualTo(10800);
        // La inclinación cuenta en positivo, da igual el lado
        assertThat(stats.inclinacionMaxima()).isEqualTo(48.0);
        assertThat(stats.velocidadMaxima()).isEqualTo(140.0);
        assertThat(stats.rutaMasLarga()).isSameAs(larga);
        assertThat(stats.rutaMasRapida()).isSameAs(larga);
        assertThat(stats.rutaMasTiempo()).isSameAs(larga);
        assertThat(stats.mediaKm()).isCloseTo(56.833, within(0.001));
    }

    @Test
    void elTotalSumaLasParadasYLasRutasAntiguasCuentanLoQueRodaron() {
        Ruta conParadas = ruta("Con parada", 50.0, 3600, 30.0, 90.0);
        conParadas.setDuracionTotalSegundos(7200L);
        Ruta antigua = ruta("Antigua", 10.0, 600, 30.0, 90.0);

        Estadisticas stats = Estadisticas.de(List.of(conParadas, antigua));

        assertThat(stats.segundos()).isEqualTo(4200);
        assertThat(stats.segundosTotales()).isEqualTo(7800);
    }

    @Test
    void sinRutasTodoACero() {
        Estadisticas stats = Estadisticas.de(List.of());

        assertThat(stats.rutas()).isZero();
        assertThat(stats.distanciaKm()).isZero();
        assertThat(stats.segundos()).isZero();
        assertThat(stats.inclinacionMaxima()).isZero();
        assertThat(stats.velocidadMaxima()).isZero();
        assertThat(stats.rutaMayorIzquierda()).isNull();
        assertThat(stats.rutaMayorDerecha()).isNull();
        assertThat(stats.rutaMasLarga()).isNull();
        assertThat(stats.rutaMasRapida()).isNull();
        assertThat(stats.rutaMasTiempo()).isNull();
        assertThat(stats.mediaKm()).isZero();
    }

    private static Ruta conLados(double izquierda, double derecha) {
        Ruta r = ruta("Lados", 10.0, 600, Math.max(izquierda, derecha), 80.0);
        r.setInclinacionMaxIzquierda(izquierda);
        r.setInclinacionMaxDerecha(derecha);
        return r;
    }

    @Test
    void recordsPorLado() {
        Ruta derecha = conLados(30, 41), izquierda = conLados(45, 20);

        Estadisticas stats = Estadisticas.de(List.of(derecha, izquierda));

        assertThat(stats.inclinacionMaxIzquierda()).isEqualTo(45.0);
        assertThat(stats.inclinacionMaxDerecha()).isEqualTo(41.0);
        assertThat(stats.rutaMayorIzquierda()).isSameAs(izquierda);
        assertThat(stats.rutaMayorDerecha()).isSameAs(derecha);
    }

    @Test
    void sinCurvasAUnLadoNoHayRecordYSiEmpatanGanaLaMasReciente() {
        Ruta reciente = conLados(0, 30), antigua = conLados(0, 30);

        Estadisticas stats = Estadisticas.de(List.of(reciente, antigua)); // vienen de más a menos reciente

        assertThat(stats.rutaMayorIzquierda()).isNull();
        assertThat(stats.rutaMayorDerecha()).isSameAs(reciente);
    }

    @Test
    void sinRutasLosRecordsPorLadoSonCero() {
        Estadisticas stats = Estadisticas.de(List.of());

        assertThat(stats.inclinacionMaxIzquierda()).isZero();
        assertThat(stats.inclinacionMaxDerecha()).isZero();
    }
}
