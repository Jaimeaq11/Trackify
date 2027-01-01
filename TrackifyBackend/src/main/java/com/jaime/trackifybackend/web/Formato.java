package com.jaime.trackifybackend.web;

import com.jaime.trackifybackend.models.Moto;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Formato de los datos para las vistas, igual que Formato.kt de la app Android
 * (en Thymeleaf se usa como ${@formato.distancia(...)}).
 */
@Component("formato")
public class Formato {

    private static final Locale ES = Locale.of("es", "ES");
    private static final Set<String> UNIDADES = Set.of("km", "km/h", "h", "min", "s");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d MMM yyyy", ES);
    private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    /** 32.456 → "32,5 km"; 1240.5 → "1.240,5 km" */
    public String distancia(double km) {
        return String.format(ES, "%,.1f km", km);
    }

    /** Solo el número: 32.456 → "32,5" */
    public String numero(double valor, int decimales) {
        return String.format(ES, "%,." + decimales + "f", valor);
    }

    /** Con un decimal solo si hace falta: 73 → "73", 73.4 → "73,4" */
    public String numero(double valor) {
        return numero(valor, Math.round(valor * 10) % 10 == 0 ? 0 : 1);
    }

    /** Bajo el nombre de la moto: marca y modelo si tiene apodo y, si no, "2019, 471 cc". Como MotoFormato de la app. */
    public String resumenMoto(Moto moto) {
        if (moto.getApodo() != null && !moto.getApodo().isBlank()) return (moto.getMarca() + " " + moto.getModelo()).trim();
        return Stream.of(moto.getAnio() == null || moto.getAnio() == 0 ? null : moto.getAnio().toString(),
                        moto.getCilindrada() > 0 ? moto.getCilindrada() + " cc" : null)
                .filter(Objects::nonNull).collect(Collectors.joining(", "));
    }

    /** 112.3 → "112 km/h" */
    public String velocidad(double kmh) {
        return String.format(ES, "%.0f km/h", kmh);
    }

    /** 42.47 → "42,5°" (siempre en positivo, da igual a qué lado) */
    public String inclinacion(double grados) {
        return String.format(ES, "%.1f°", Math.abs(grados));
    }

    /** 754 s → "12:34"; 5045 s → "1:24:05" */
    public String duracion(long segundos) {
        long h = segundos / 3600, m = (segundos % 3600) / 60, s = segundos % 60;
        return h > 0 ? String.format(ES, "%d:%02d:%02d", h, m, s) : String.format(ES, "%02d:%02d", m, s);
    }

    /** 34800 s → "9 h 40 min"; 1500 s → "25 min" */
    public String tiempoTotal(long segundos) {
        long h = segundos / 3600, m = (segundos % 3600) / 60;
        return h > 0 ? h + " h " + m + " min" : m + " min";
    }

    /** "Total 3 h 10 min", o null si no hubo paradas (o la ruta es de antes de detectarlas). */
    public String totalConParadas(long enMarcha, Long total) {
        return total == null || total <= enMarcha ? null : "Total " + tiempoTotal(total);
    }

    /** El tiempo con las paradas ("3 h 10"), o null si no las hubo (o la ruta es de antes de detectarlas). */
    public String totalCorto(long enMarcha, Long total) {
        return total == null || total / 60 <= enMarcha / 60 ? null : duracionCorta(total);
    }

    /** "1 h 32", "44 min", "15 s" */
    public String duracionCorta(long segundos) {
        if (segundos < 60) return segundos + " s";
        return segundos < 3600 ? segundos / 60 + " min" : String.format(ES, "%d h %02d", segundos / 3600, segundos % 3600 / 60);
    }

    /** Máxima de una ruta o moto: un 0 exacto es que no se midió (sin giróscopo, o sin llegar a 10 km/h). */
    public String maxima(double grados) {
        return grados == 0 ? "—" : inclinacion(grados);
    }

    /** Un trozo de un dato: el número, en grande, o su unidad, en pequeño. */
    public record Trozo(String texto, boolean unidad) {
    }

    /** "1 h 32" → "1", "h" en pequeño, "32". */
    public List<Trozo> trozos(String dato) {
        return Arrays.stream(dato.split(" ")).map(t -> new Trozo(t, UNIDADES.contains(t))).toList();
    }

    // ---------- La moto inclinada (fragments/datos.html), como MotoInclinadaView de la app ----------

    /** Dónde apoya la rueda, a lo ancho: se deja sitio hacia el lado al que cae, y casi recta va más al centro. */
    public String pieMoto(double grados, boolean izquierda) {
        double aire = 42 + 60 * Math.max(0, 1 - Math.abs(grados) / 20);
        return decimal(izquierda ? 204 - aire : aire);
    }

    /** El giro de la moto en el SVG: negativo hacia la izquierda. */
    public String giroMoto(double grados, boolean izquierda) {
        return decimal((izquierda ? -1 : 1) * Math.min(90, Math.abs(grados)));
    }

    /** El sector relleno entre la vertical y la moto. */
    public String anguloMoto(double grados, boolean izquierda) {
        double a = Math.toRadians(Math.min(90, Math.abs(grados)));
        return "M0 0V-180A180 180 0 0 " + (izquierda ? 0 : 1) + " " + decimal((izquierda ? -180 : 180) * Math.sin(a))
                + " " + decimal(-180 * Math.cos(a)) + "Z";
    }

    private static String decimal(double valor) {
        return String.format(Locale.ROOT, "%.1f", valor);
    }

    /** Velocidad media de la ruta a partir de distancia y duración. */
    public String velocidadMedia(double km, long segundos) {
        return segundos > 0 ? velocidad(km / (segundos / 3600.0)) : "—";
    }

    /** 2026-12-06 → "6 dic 2026" */
    public String fecha(LocalDate fecha) {
        return fecha == null ? "Sin fecha" : FECHA.format(fecha).replace(".", "");
    }

    /** 2026-12-06 → "Domingo, 6 de diciembre de 2026" */
    public String fechaLarga(LocalDate fecha) {
        if (fecha == null) return "Sin fecha";
        String texto = FECHA_LARGA.format(fecha);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    public String hora(LocalTime hora) {
        return hora == null ? "" : HORA.format(hora);
    }

    /** "10:15 – 11:40", o solo la hora de inicio si no hay fin. */
    public String horario(LocalTime inicio, LocalTime fin) {
        if (inicio == null) return "";
        return fin == null ? "Inicio " + hora(inicio) : hora(inicio) + " – " + hora(fin);
    }

    /** Franja de inclinación (mismos cortes y colores que el mapa de la app): baja, media, alta, extrema. */
    public String franja(double grados) {
        double g = Math.abs(grados);
        if (g < 15) return "baja";
        if (g < 30) return "media";
        if (g < 40) return "alta";
        return "extrema";
    }

    public double abs(double valor) {
        return Math.abs(valor);
    }

    /** Inicial para el avatar cuando no hay foto. */
    public String inicial(String nombre, String email) {
        String base = (nombre != null && !nombre.isBlank()) ? nombre.trim() : (email == null ? "" : email.trim());
        return base.isEmpty() ? "P" : base.substring(0, 1).toUpperCase(ES);
    }

    /**
     * Solo se muestran fotos que el navegador puede abrir: las de Google (https) y las subidas
     * desde la web (/imagenes/perfiles/...). Las de la app Android son archivos del móvil (file://).
     */
    public boolean fotoVisible(String fotoURL) {
        if (fotoURL == null || fotoURL.isBlank() || fotoURL.contains("sin_foto")) return false;
        return fotoURL.startsWith("https://") || fotoURL.startsWith("http://") || fotoURL.startsWith("/imagenes/perfiles/");
    }
}
