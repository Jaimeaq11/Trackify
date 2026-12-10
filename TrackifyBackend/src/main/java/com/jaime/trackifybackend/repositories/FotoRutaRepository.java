package com.jaime.trackifybackend.repositories;

import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FotoRutaRepository extends JpaRepository<FotoRuta, Long> {

    List<FotoRuta> findByRutaOrderByIdAsc(Ruta ruta);

    long countByRuta(Ruta ruta);

    /** URLs de todas las fotos de las rutas de un usuario (para borrarlas del almacén con su cuenta). */
    @Query("select f.url from FotoRuta f where f.ruta.usuario = :usuario")
    List<String> urlsDeUsuario(@Param("usuario") Usuario usuario);
}
