package com.jaime.trackifybackend.comunidad.modelos;

import com.jaime.trackifybackend.models.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Alguien que sigue a otro, o que lo ha pedido. */
@Entity
@Table(name = "seguimiento", uniqueConstraints =
    @UniqueConstraint(name = "seguimiento_unico", columnNames = {"seguidor_id", "seguido_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Seguimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public enum Estado { PENDIENTE, ACEPTADO }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seguidor_id", nullable = false)
    private Usuario seguidor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seguido_id", nullable = false)
    private Usuario seguido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Estado estado;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
}
