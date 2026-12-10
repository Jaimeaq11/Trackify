package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Moto del piloto. Cada moto puede llevar como mucho un dispositivo Trackify. */
@Entity
@Table(name = "moto")
@Getter
@Setter
@NoArgsConstructor
public class Moto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String marca;

    @Column(nullable = false)
    private String modelo;

    /** Nombre cariñoso opcional ("La Negra"). */
    private String apodo;

    private Integer anio;
    private int cilindrada;
    private String color;
    private double potencia;
    private String fotoURL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    @JsonIgnore
    private Usuario usuario;

    @OneToOne(mappedBy = "moto", fetch = FetchType.LAZY)
    @JsonIgnore
    private Dispositivo dispositivo;

    /** Lo que se enseña en listas: el apodo si tiene, si no "Marca Modelo". */
    @JsonProperty("nombre")
    public String getNombreVisible() {
        if (apodo != null && !apodo.isBlank()) return apodo;
        return (marca + " " + modelo).trim();
    }

    /** Serie del dispositivo vinculado (null si no tiene). */
    @JsonProperty("dispositivoSerie")
    public String getDispositivoSerie() {
        return dispositivo == null ? null : dispositivo.getSerie();
    }
}
