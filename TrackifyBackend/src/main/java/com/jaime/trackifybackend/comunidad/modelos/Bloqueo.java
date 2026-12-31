package com.jaime.trackifybackend.comunidad.modelos;

import com.jaime.trackifybackend.models.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Alguien que no quiere saber nada de otro: ninguno de los dos ve al otro. */
@Entity
@Table(name = "bloqueo", uniqueConstraints =
    @UniqueConstraint(name = "bloqueo_unico", columnNames = {"bloqueador_id", "bloqueado_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Bloqueo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bloqueador_id", nullable = false)
    private Usuario bloqueador;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bloqueado_id", nullable = false)
    private Usuario bloqueado;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
}
