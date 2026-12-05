package com.jaime.eltumbometro.repositories;

import com.jaime.eltumbometro.models.Ruta;
import com.jaime.eltumbometro.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RutaRepository extends JpaRepository<Ruta, Long> {

    List<Ruta> findByUsuarioOrderByFechaDesc(Usuario usuario);
}