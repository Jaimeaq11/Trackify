package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Moto;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RutaRepository extends JpaRepository<Ruta, Long> {

    List<Ruta> findByUsuarioOrderByFechaDesc(Usuario usuario);

    /** Para la web: más recientes primero (fecha y hora de inicio). */
    List<Ruta> findByUsuarioOrderByFechaDescHoraInicioDesc(Usuario usuario);

    /** Una ruta solo si pertenece al usuario (así nadie ve rutas ajenas cambiando el id de la URL). */
    Optional<Ruta> findByIdAndUsuario(Long id, Usuario usuario);

    List<Ruta> findByMotoOrderByFechaDescHoraInicioDesc(Moto moto);

    /** Al borrar una moto sus rutas se conservan, solo pierden la moto. */
    @Modifying
    @Query("update Ruta r set r.moto = null where r.moto = :moto")
    int quitarMoto(@Param("moto") Moto moto);

    long countByUsuario(Usuario usuario);

    /** Para el panel de admin. */
    List<Ruta> findAllByOrderByFechaDescHoraInicioDesc();

    @Query("select coalesce(sum(r.distanciaKm), 0) from Ruta r")
    double distanciaTotal();
}
