package com.jaime.trackifybackend.web;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Formatos que se ven en la web (los mismos que en la app). */
class FormatoTest {

    private final Formato formato = new Formato();

    @Test
    void duracionConYSinHoras() {
        assertThat(formato.duracion(0)).isEqualTo("00:00");
        assertThat(formato.duracion(754)).isEqualTo("12:34");
        assertThat(formato.duracion(5045)).isEqualTo("1:24:05");
    }

    @Test
    void tiempoTotal() {
        assertThat(formato.tiempoTotal(1500)).isEqualTo("25 min");
        assertThat(formato.tiempoTotal(34800)).isEqualTo("9 h 40 min");
    }

    @Test
    void elTotalSoloSaleSiHuboParadas() {
        assertThat(formato.totalConParadas(3600, 11400L)).isEqualTo("Total 3 h 10 min");
        assertThat(formato.totalConParadas(3600, 3600L)).isNull();
        assertThat(formato.totalConParadas(3600, null)).isNull();
    }

    @Test
    void losTresTiemposSoloSalenSiHuboParadasYCuadran() {
        assertThat(formato.tiemposConParadas(3600, 11400L)).containsExactly("1 h 00", "2 h 10", "3 h 10");
        assertThat(formato.tiemposConParadas(2150, 3610L)).containsExactly("35 min", "25 min", "1 h 00");
        assertThat(formato.tiemposConParadas(3600, 3630L)).isNull();
        assertThat(formato.tiemposConParadas(3600, null)).isNull();
    }

    @Test
    void numerosConComaDecimal() {
        assertThat(formato.distancia(32.456)).isEqualTo("32,5 km");
        assertThat(formato.velocidad(112.3)).isEqualTo("112 km/h");
        assertThat(formato.inclinacion(-42.47)).isEqualTo("42,5°");
    }

    @Test
    void velocidadMedia() {
        assertThat(formato.velocidadMedia(60, 3600)).isEqualTo("60 km/h");
        assertThat(formato.velocidadMedia(10, 0)).isEqualTo("—");
    }

    @Test
    void franjasDeTumbada() {
        assertThat(formato.franja(10)).isEqualTo("baja");
        assertThat(formato.franja(15)).isEqualTo("media");
        assertThat(formato.franja(-35)).isEqualTo("alta");
        assertThat(formato.franja(40)).isEqualTo("extrema");
    }

    @Test
    void fechasYHoras() {
        assertThat(formato.fecha(LocalDate.of(2026, 12, 6))).isEqualTo("6 dic 2026");
        assertThat(formato.fecha(null)).isEqualTo("Sin fecha");
        assertThat(formato.fechaLarga(LocalDate.of(2026, 12, 6))).isEqualTo("Domingo, 6 de diciembre de 2026");
        assertThat(formato.horario(LocalTime.of(10, 15), LocalTime.of(11, 40))).isEqualTo("10:15 – 11:40");
        assertThat(formato.horario(LocalTime.of(10, 15), null)).isEqualTo("Inicio 10:15");
    }

    @Test
    void inicialDelAvatar() {
        assertThat(formato.inicial("jaime", "x@test.com")).isEqualTo("J");
        assertThat(formato.inicial("  ", "piloto@test.com")).isEqualTo("P");
        assertThat(formato.inicial(null, null)).isEqualTo("P");
    }

    @Test
    void soloSeMuestranFotosQueElNavegadorPuedeAbrir() {
        assertThat(formato.fotoVisible("https://lh3.googleusercontent.com/foto")).isTrue();
        assertThat(formato.fotoVisible("/imagenes/perfiles/abc.jpg")).isTrue();
        assertThat(formato.fotoVisible("file:///data/user/0/avatar.jpg")).isFalse();
        assertThat(formato.fotoVisible("")).isFalse();
        assertThat(formato.fotoVisible(null)).isFalse();
    }
}
