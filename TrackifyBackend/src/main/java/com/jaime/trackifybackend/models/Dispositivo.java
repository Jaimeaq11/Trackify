package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Dispositivo Trackify (ESP32). Lo da de alta un admin con su serie y su PIN;
 * después un usuario lo vincula a una de sus motos metiendo ese PIN.
 * Mientras tenga dueño, nadie más puede vincularlo.
 */
@Entity
@Table(name = "dispositivo")
@Getter
@Setter
@NoArgsConstructor
public class Dispositivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Últimos 6 caracteres de la MAC del ESP32 en mayúsculas (se anuncia como Trackify-XXXXXX). */
    @Column(nullable = false, unique = true, length = 12)
    private String serie;

    /** PIN BLE de 6 dígitos cifrado con BCrypt (nunca se guarda en claro). */
    @Column(nullable = false)
    @JsonIgnore
    private String pinHash;

    private String notas;

    private LocalDateTime fechaAlta;
    private LocalDateTime fechaVinculacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    @JsonIgnore
    private Usuario usuario;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moto_id", unique = true)
    @JsonIgnore
    private Moto moto;

    @PrePersist
    void alCrear() {
        if (fechaAlta == null) fechaAlta = LocalDateTime.now();
    }

    @JsonProperty("motoId")
    public Long getMotoId() {
        return moto == null ? null : moto.getId();
    }

    @JsonProperty("motoNombre")
    public String getMotoNombre() {
        return moto == null ? null : moto.getNombreVisible();
    }

    /** Nombre con el que se anuncia por Bluetooth. */
    @JsonProperty("nombreBle")
    public String getNombreBle() {
        return "Trackify-" + serie;
    }

    /** Normaliza lo que escribe la gente: "trackify-a1b2c3 " → "A1B2C3". */
    public static String normalizarSerie(String serie) {
        if (serie == null) return "";
        String s = serie.trim().toUpperCase();
        if (s.startsWith("TRACKIFY-")) s = s.substring("TRACKIFY-".length());
        return s.replaceAll("[^0-9A-F]", "");
    }
}
