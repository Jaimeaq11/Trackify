package com.jaime.trackifybackend.web;

import com.jaime.trackifybackend.models.Moto;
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
    void elTotalCortoSoloSaleSiHuboParadas() {
        assertThat(formato.totalCorto(3600, 11400L)).isEqualTo("3 h 10");
        assertThat(formato.totalCorto(3600, 3630L)).isNull();
        assertThat(formato.totalCorto(3600, null)).isNull();
    }

    @Test
    void duracionCorta() {
        assertThat(formato.duracionCorta(15)).isEqualTo("15 s");
        assertThat(formato.duracionCorta(2150)).isEqualTo("35 min");
        assertThat(formato.duracionCorta(5520)).isEqualTo("1 h 32");
    }

    @Test
    void lasUnidadesSeSeparanDelNumero() {
        assertThat(formato.trozos("1 h 32")).containsExactly(
                new Formato.Trozo("1", false), new Formato.Trozo("h", true), new Formato.Trozo("32", false));
        assertThat(formato.trozos("—")).containsExactly(new Formato.Trozo("—", false));
    }

    @Test
    void laMotoSeInclinaSusGradosHaciaSuLado() {
        assertThat(formato.maxima(0)).isEqualTo("—");
        assertThat(formato.maxima(41.5)).isEqualTo("41,5°");
        assertThat(formato.giroMoto(41.5, true)).isEqualTo("-41.5");
        assertThat(formato.pieMoto(41.5, true)).isEqualTo("162.0");
        assertThat(formato.pieMoto(41.5, false)).isEqualTo("42.0");
        assertThat(formato.pieMoto(0, false)).isEqualTo("102.0");
        assertThat(formato.anguloMoto(30, false)).isEqualTo("M0 0V-180A180 180 0 0 1 90.0 -155.9Z");
    }

    @Test
    void numerosConComaDecimal() {
        assertThat(formato.distancia(32.456)).isEqualTo("32,5 km");
        assertThat(formato.distancia(1240.5)).isEqualTo("1.240,5 km");
        assertThat(formato.velocidad(112.3)).isEqualTo("112 km/h");
        assertThat(formato.inclinacion(-42.47)).isEqualTo("42,5°");
    }

    @Test
    void velocidadMedia() {
        assertThat(formato.velocidadMedia(60, 3600)).isEqualTo("60 km/h");
        assertThat(formato.velocidadMedia(10, 0)).isEqualTo("—");
    }

    @Test
    void franjasDeInclinacion() {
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

    @Test
    void laMotoNoRepiteSuNombre() {
        Moto moto = new Moto();
        moto.setMarca("Honda");
        moto.setModelo("CB500F");
        moto.setAnio(2019);
        moto.setCilindrada(471);
        assertThat(formato.resumenMoto(moto)).isEqualTo("2019, 471 cc");
        moto.setApodo("La Negra");
        assertThat(formato.resumenMoto(moto)).isEqualTo("Honda CB500F");
    }

    @Test
    void elDecimalSoloSaleSiHaceFalta() {
        assertThat(formato.numero(73)).isEqualTo("73");
        assertThat(formato.numero(73.4)).isEqualTo("73,4");
    }
}
