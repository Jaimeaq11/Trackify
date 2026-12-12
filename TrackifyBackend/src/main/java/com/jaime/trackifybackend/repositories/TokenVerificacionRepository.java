package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.TokenVerificacion;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenVerificacionRepository extends JpaRepository<TokenVerificacion, Long> {

    Optional<TokenVerificacion> findByTokenHash(String tokenHash);

    /** Al reenviar, el enlace anterior deja de valer. */
    @Modifying
    @Query("update TokenVerificacion t set t.usado = true where t.usuario = :usuario and t.usado = false")
    int invalidarDeUsuario(@Param("usuario") Usuario usuario);

    long countByUsuarioAndCaducaAfter(Usuario usuario, LocalDateTime desde);
}
