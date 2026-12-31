package com.jaime.trackifybackend.comunidad.modelos;

import com.jaime.trackifybackend.models.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Un "me gusta" de alguien en una publicación. */
@Entity
@Table(name = "me_gusta", uniqueConstraints =
    @UniqueConstraint(name = "me_gusta_unico", columnNames = {"publicacion_id", "usuario_id"}))
@Getter
@Setter
@NoArgsConstructor
public class MeGusta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "publicacion_id", nullable = false)
    private Publicacion publicacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;
}
