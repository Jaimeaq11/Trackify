package com.jaime.trackifybackend.comunidad.modelos;

import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Una ruta que su dueño enseña a los demás, con el recorrido ya recortado. Lo demás se lee de la ruta. */
@Entity
@Table(name = "publicacion")
@Getter
@Setter
@NoArgsConstructor
public class Publicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ruta_id", nullable = false, unique = true)
    private Ruta ruta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Usuario autor;

    /** Sin sitios ocultos ni inclinación (ver RecorteRuta); vacía si no hay mapa que enseñar. */
    @Column(columnDefinition = "text", nullable = false)
    private String trazada;

    private boolean ensenarInclinacion;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
}
