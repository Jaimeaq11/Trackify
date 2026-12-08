package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.Datos;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DatosRepository extends JpaRepository<Datos, Long> {

    /** Puntos de una ruta en el orden en que se grabaron. */
    List<Datos> findByRutaOrderByIdAsc(Ruta ruta);

    /** Solo [rutaId, latitud, longitud] de todas las rutas de un usuario (mapa general, ligero). */
    @Query("select d.ruta.id, d.latitud, d.longitud from Datos d " +
           "where d.ruta.usuario = :usuario order by d.ruta.id, d.id")
    List<Object[]> coordenadasDeUsuario(@Param("usuario") Usuario usuario);
}
