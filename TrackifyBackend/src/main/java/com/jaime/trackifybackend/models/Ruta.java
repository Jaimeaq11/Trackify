package com.jaime.trackifybackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.ToString;
import lombok.EqualsAndHashCode;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ruta", uniqueConstraints =
    @UniqueConstraint(name = "ruta_clave_subida_unica", columnNames = {"usuario_id", "clave_subida"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Ruta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;
    private LocalDate fecha;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    /** Como mucho {@link #DESCRIPCION_MAX} caracteres (ver setDescripcion). */
    private String descripcion;
    private double distanciaKm;
    /** Tiempo en marcha, sin las paradas. */
    private long duracionSegundos;
    /** Tiempo con las paradas incluidas; vacío en las rutas de antes de detectarlas. */
    private Long duracionTotalSegundos;
    private double velocidadMaxima;
    private double inclinacionMaxima;
    /** Mayor tumbada a cada lado (en positivo); 0 si no hubo curvas a ese lado. */
    private double inclinacionMaxIzquierda;
    private double inclinacionMaxDerecha;
    /** El recorrido reducido para dibujarlo en el listado (ver Trazada); vacío si no hubo GPS. */
    @Column(columnDefinition = "text")
    private String trazada;

    /**
     * La pone la app: si reintenta una subida que sí había llegado, se reconoce y no se duplica. Se le devuelve al
     * dueño para que sepa cuál de su cola es; los demás nunca reciben la ruta, sino la publicación.
     */
    @Column(name = "clave_subida", length = 36)
    private String claveSubida;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Origen origen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Usuario usuario;

    /** Moto con la que se hizo la ruta (vacía en las rutas antiguas o si se borró la moto). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moto_id")
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Moto moto;

    /** Fotos que el piloto ha añadido a la ruta (el listado las enseña en pequeño). */
    @OneToMany(mappedBy = "ruta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<FotoRuta> fotos = new ArrayList<>();

    /** Si los demás la ven en la comunidad. No es una columna: solo la rellena RutaController al listar y al editar. */
    @Transient
    private Boolean publicada;

    /** Lo que cabe en la columna. */
    public static final int DESCRIPCION_MAX = 255;

    /**
     * Lo que no cabe se recorta en vez de fallar: las apps hasta la 1.8 no ponen límite, y con un error
     * volverían a intentarlo siempre y la ruta no llegaría nunca.
     */
    public void setDescripcion(String descripcion) {
        if (descripcion != null && descripcion.length() > DESCRIPCION_MAX) {
            // Un emoji ocupa dos: si el corte cae en medio, se queda fuera entero
            boolean partido = Character.isHighSurrogate(descripcion.charAt(DESCRIPCION_MAX - 1));
            descripcion = descripcion.substring(0, partido ? DESCRIPCION_MAX - 1 : DESCRIPCION_MAX);
        }
        this.descripcion = descripcion;
    }

    @JsonProperty("motoId")
    public Long getMotoId() {
        return moto == null ? null : moto.getId();
    }

    @JsonProperty("motoNombre")
    public String getMotoNombre() {
        return moto == null ? null : moto.getNombreVisible();
    }

    // No se manda en el listado de rutas (pesaría muchísimo); los puntos
    // se piden aparte con GET /api/rutas/{id}/puntos al abrir el detalle
    @OneToMany(mappedBy = "ruta", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<Datos> puntos = new ArrayList<>();
}
