package com.jaime.trackifybackend.comunidad.repositorios;

import com.jaime.trackifybackend.comunidad.modelos.SitioOculto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SitioOcultoRepository extends JpaRepository<SitioOculto, Long> {

    List<SitioOculto> findByUsuarioIdOrderById(Long usuarioId);

    List<SitioOculto> findByUsuarioIdAndBorradoFalseOrderById(Long usuarioId);

    Optional<SitioOculto> findByIdAndUsuarioIdAndBorradoFalse(Long id, Long usuarioId);
}
