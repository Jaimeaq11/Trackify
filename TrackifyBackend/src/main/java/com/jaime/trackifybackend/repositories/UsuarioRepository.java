package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);
    boolean existsByEmail(String email);

    long countByRolIgnoreCase(String rol);
    List<Usuario> findByRolIgnoreCase(String rol);

    Optional<Usuario> findByNombreUsuario(String nombreUsuario);

    /** Suelto, sin guardar el usuario entero, para no pisar otros cambios. Devuelve 0 si ya no existe. */
    @Modifying
    @Query("update Usuario u set u.comunidadSuspendida = :suspendida where u.id = :id")
    int cambiarSuspension(@Param("id") Long id, @Param("suspendida") boolean suspendida);

    List<Usuario> findAllByOrderByIdDesc();
}
