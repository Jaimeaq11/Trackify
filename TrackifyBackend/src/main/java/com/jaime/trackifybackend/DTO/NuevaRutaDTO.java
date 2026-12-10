package com.jaime.trackifybackend.DTO;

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
    private long duracionSegundos;
    private double velocidadMaxima;
    private double inclinacionMaxima;
    private List<PuntoDTO> puntos;

    /** Moto elegida en la app (opcional). */
    private Long motoId;

    /** Dispositivo con el que se grabó, ej. "A1B2C3" (opcional): manda sobre motoId. */
    private String dispositivoSerie;

    @Data
    public static class PuntoDTO {
        private double latitud;
        private double longitud;
        private double velocidad;
        private double inclinacion;
        private LocalTime hora;
    }
}