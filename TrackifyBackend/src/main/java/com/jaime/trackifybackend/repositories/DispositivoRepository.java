package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Dispositivo;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DispositivoRepository extends JpaRepository<Dispositivo, Long> {

    Optional<Dispositivo> findBySerie(String serie);

    boolean existsBySerie(String serie);

    List<Dispositivo> findByUsuarioOrderBySerieAsc(Usuario usuario);

    List<Dispositivo> findAllByOrderByFechaAltaDesc();

    Optional<Dispositivo> findByMoto(Moto moto);

    /** Deja libres los dispositivos de un usuario (al borrar su cuenta). */
    @Modifying
    @Query("update Dispositivo d set d.usuario = null, d.moto = null, d.fechaVinculacion = null where d.usuario = :usuario")
    int liberarDeUsuario(@Param("usuario") Usuario usuario);

    long countByUsuarioIsNotNull();
}
