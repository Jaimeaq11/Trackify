package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Foto que el piloto añade a una ruta (guardada en Supabase Storage). */
@Entity
@Table(name = "foto_ruta")
@Getter
@Setter
@NoArgsConstructor
public class FotoRuta {

    public static final int MAX_POR_RUTA = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String url;

    /** Copia pequeña para los listados; vacía en las fotos antiguas y en las que no se pudieron reducir. */
    @Column(length = 500)
    @JsonIgnore
    private String miniUrl;

    /** Se sabe que no lleva dentro la ubicación; las de antes se limpian al publicar la ruta. */
    @Column(nullable = false, columnDefinition = "boolean default false")
    @JsonIgnore
    private boolean limpia = false;

    private LocalDateTime fecha;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ruta_id", nullable = false)
    @JsonIgnore
    private Ruta ruta;

    /** La que se enseña en pequeño: la copia reducida o, si no hay, la original. */
    @JsonProperty("miniatura")
    public String getMiniatura() {
        return miniUrl == null ? url : miniUrl;
    }

    @PrePersist
    void alCrear() {
        if (fecha == null) fecha = LocalDateTime.now();
    }
}
