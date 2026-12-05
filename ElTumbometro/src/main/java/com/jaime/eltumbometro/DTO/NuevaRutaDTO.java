package com.jaime.eltumbometro.DTO;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Data
public class NuevaRutaDTO {
    private String emailUsuario; // Temporal hasta meter JWT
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

    @Data
    public static class PuntoDTO {
        private double latitud;
        private double longitud;
        private double velocidad;
        private double inclinacion;
        private LocalTime hora;
    }
}