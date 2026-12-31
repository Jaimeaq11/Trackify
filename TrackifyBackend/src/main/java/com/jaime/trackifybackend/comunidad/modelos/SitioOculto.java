package com.jaime.trackifybackend.comunidad.modelos;

import com.jaime.trackifybackend.models.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Un sitio cerca del que los demás no ven las rutas de su dueño. El desvío no sale nunca del servidor. */
@Entity
@Table(name = "sitio_oculto")
@Getter
@Setter
@NoArgsConstructor
public class SitioOculto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 40)
    private String nombre;

    /** El punto real. */
    private double latitud;
    private double longitud;

    @Column(name = "distancia_m")
    private int distanciaM;

    /** Cuánto se aparta el centro del punto real, como fracción de la distancia. */
    private double desvioNorte;
    private double desvioEste;

    /** La mayor distancia que ha tenido, con su propio desvío: con ella se recalcula lo ya publicado. */
    @Column(name = "distancia_maxima_m")
    private int distanciaMaximaM;
    private double desvioMaximaNorte;
    private double desvioMaximaEste;

    /** Quitado por su dueño, pero hace falta mientras tenga algo publicado. */
    private boolean borrado;
}
