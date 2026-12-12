package com.jaime.trackifybackend.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Enlace para confirmar el correo al registrarse. Igual que en la recuperación,
 * en la BD solo se guarda el hash SHA-256 del token.
 */
@Entity
@Table(name = "token_verificacion")
@Getter
@Setter
@NoArgsConstructor
public class TokenVerificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime caduca;

    private boolean usado = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    public boolean esValido() {
        return !usado && LocalDateTime.now().isBefore(caduca);
    }
}
