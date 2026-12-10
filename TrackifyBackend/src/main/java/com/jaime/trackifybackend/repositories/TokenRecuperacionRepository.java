package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.TokenRecuperacion;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {

    Optional<TokenRecuperacion> findByTokenHash(String tokenHash);

    /** Invalida los enlaces anteriores al pedir uno nuevo o al cambiar la contraseña. */
    @Modifying
    @Query("update TokenRecuperacion t set t.usado = true where t.usuario = :usuario and t.usado = false")
    int invalidarDeUsuario(@Param("usuario") Usuario usuario);

    long countByUsuarioAndCaducaAfter(Usuario usuario, LocalDateTime desde);
}
