package com.jaime.trackifybackend.repositories;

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
}
