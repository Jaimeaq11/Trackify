package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "datos")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Datos {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double latitud;
    private double longitud;
    private double velocidad;
    /** Sin signo: hacia dónde va en {@link #lado}. */
    private double inclinacion;
    /** Vacío en las rutas de antes de guardarlo. */
    @Enumerated(EnumType.STRING)
    private Lado lado;
    private LocalTime hora;

    /**
     * Calidad del GPS del dispositivo (satélites usados y HDOP: 1 es muy buena, más de 5 mala). Solo para revisar
     * las rutas en la base de datos: no se manda a la app ni a la web. Vacíos con el móvil y en las rutas antiguas.
     */
    @JsonIgnore
    private Integer satelites;
    @JsonIgnore
    private Double hdop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ruta_id", nullable = false)
    @JsonIgnore
    private Ruta ruta;
}