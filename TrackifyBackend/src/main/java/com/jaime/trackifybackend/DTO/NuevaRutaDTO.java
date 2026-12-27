package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Lado;
import com.jaime.trackifybackend.models.Origen;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Data
public class NuevaRutaDTO {
    private String nombre;
    private String descripcion;
    private LocalDate fecha;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private double distanciaKm;
    /** Tiempo en marcha, sin las paradas. */
    private long duracionSegundos;
    /** Con las paradas incluidas (opcional: las versiones antiguas de la app no lo mandan). */
    @PositiveOrZero
    private Long duracionTotalSegundos;
    private double velocidadMaxima;
    /** Las tumbadas se guardan sin signo (el lado va en Izquierda/Derecha). */
    @PositiveOrZero
    private double inclinacionMaxima;
    @NotNull
    @PositiveOrZero
    private Double inclinacionMaxIzquierda;
    @NotNull
    @PositiveOrZero
    private Double inclinacionMaxDerecha;

    /** DISPOSITIVO o MOVIL. */
    @NotNull
    private Origen origen;

    private List<PuntoDTO> puntos;

    /** Moto elegida en la app (opcional). */
    private Long motoId;

    /** Dispositivo con el que se grabó, ej. "A1B2C3" (opcional): manda sobre motoId. */
    private String dispositivoSerie;

    /** La misma en cada reintento, para no guardar la ruta dos veces (opcional: las apps antiguas no la mandan). */
    @Size(max = 36)
    private String claveSubida;

    @Data
    public static class PuntoDTO {
        private double latitud;
        private double longitud;
        private double velocidad;
        private double inclinacion;
        /** Opcional: las versiones antiguas de la app no lo mandan. */
        private Lado lado;
        private LocalTime hora;
        /** Calidad del GPS del dispositivo (opcionales). */
        private Integer satelites;
        private Double hdop;
    }
}