package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Moto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RutaRepository extends JpaRepository<Ruta, Long> {

    /**
     * Más recientes primero: por fecha y, en el mismo día, por hora de inicio.
     * Trae las fotos y la moto en la misma consulta; si no, serían dos más por cada ruta.
     */
    @EntityGraph(attributePaths = {"fotos", "moto"})
    List<Ruta> findByUsuarioOrderByFechaDescHoraInicioDesc(Usuario usuario);

    /** Una ruta solo si pertenece al usuario (así nadie ve rutas ajenas cambiando el id de la URL). */
    Optional<Ruta> findByIdAndUsuario(Long id, Usuario usuario);

    /** La ruta que ya se guardó con esa clave, si la app está repitiendo la subida. */
    Optional<Ruta> findByUsuarioAndClaveSubida(Usuario usuario, String claveSubida);

    @EntityGraph(attributePaths = "fotos")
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
