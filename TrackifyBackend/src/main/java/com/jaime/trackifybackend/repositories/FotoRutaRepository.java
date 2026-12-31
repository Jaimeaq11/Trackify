package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface FotoRutaRepository extends JpaRepository<FotoRuta, Long> {

    List<FotoRuta> findByRutaOrderByIdAsc(Ruta ruta);

    long countByRuta(Ruta ruta);

    /** Todas las fotos de las rutas de un usuario (para borrarlas del almacén con su cuenta). */
    @Query("select f from FotoRuta f where f.ruta.usuario = :usuario")
    List<FotoRuta> deUsuario(@Param("usuario") Usuario usuario);

    /** Devuelve 0 si la foto ya no está o ha cambiado. */
    @Modifying
    @Transactional
    @Query("update FotoRuta f set f.url = :nueva, f.limpia = true where f.id = :id and f.url = :vieja")
    int cambiarPorLimpia(@Param("id") Long id, @Param("vieja") String vieja, @Param("nueva") String nueva);
}
