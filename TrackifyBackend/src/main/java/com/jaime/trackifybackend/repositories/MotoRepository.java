package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MotoRepository extends JpaRepository<Moto, Long> {

    List<Moto> findByUsuarioOrderByIdAsc(Usuario usuario);

    /** Una moto solo si es del usuario (así nadie toca motos ajenas cambiando el id). */
    Optional<Moto> findByIdAndUsuario(Long id, Usuario usuario);
}
