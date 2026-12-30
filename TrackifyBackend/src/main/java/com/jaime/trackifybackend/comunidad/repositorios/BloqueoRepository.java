package com.jaime.trackifybackend.comunidad.repositorios;

import com.jaime.trackifybackend.comunidad.modelos.Bloqueo;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BloqueoRepository extends JpaRepository<Bloqueo, Long> {

    boolean existsByBloqueadorIdAndBloqueadoId(Long bloqueador, Long bloqueado);

    /** Los que han salido de la comunidad siguen bloqueados, pero no salen hasta que vuelvan. */
    @Query("select a from Bloqueo b join b.bloqueado a where b.bloqueador.id = :id and a.nombreUsuario is not null order by b.id desc")
    List<Usuario> bloqueadosPor(@Param("id") Long id);
}
