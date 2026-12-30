package com.jaime.trackifybackend.comunidad.repositorios;

import com.jaime.trackifybackend.comunidad.modelos.Seguimiento;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Quién sigue a quién, y las listas de gente. En todas, "a" es la persona que se enseña. */
public interface SeguimientoRepository extends JpaRepository<Seguimiento, Long> {

    /** Está en la comunidad y ni suspendida ni bloqueada por un admin. */
    String ACTIVO_A = " a.comunidadDesde is not null and a.comunidadSuspendida = false and a.bloqueado = false ";

    /** Ninguno de los dos ha bloqueado al otro. */
    String SIN_BLOQUEO = " and not exists (select 1 from Bloqueo b where (b.bloqueador = a and b.bloqueado.id = :mira) "
            + "or (b.bloqueador.id = :mira and b.bloqueado = a)) ";

    Optional<Seguimiento> findBySeguidorIdAndSeguidoId(Long seguidorId, Long seguidoId);

    List<Seguimiento> findBySeguidorIdAndSeguidoIdIn(Long seguidorId, Collection<Long> seguidos);

    @Query("select a from Seguimiento s join s.seguidor a where s.seguido.id = :id and s.estado = :estado and " + ACTIVO_A + SIN_BLOQUEO + "order by s.id desc")
    List<Usuario> seguidores(@Param("id") Long id, @Param("estado") Seguimiento.Estado estado, @Param("mira") Long mira);

    @Query("select a from Seguimiento s join s.seguido a where s.seguidor.id = :id and s.estado = ACEPTADO and " + ACTIVO_A + SIN_BLOQUEO + "order by s.id desc")
    List<Usuario> seguidos(@Param("id") Long id, @Param("mira") Long mira);

    @Query("select count(s) from Seguimiento s join s.seguidor a where s.seguido.id = :id and s.estado = :estado and " + ACTIVO_A)
    long contarSeguidores(@Param("id") Long id, @Param("estado") Seguimiento.Estado estado);

    @Query("select count(s) from Seguimiento s join s.seguido a where s.seguidor.id = :id and s.estado = ACEPTADO and " + ACTIVO_A)
    long contarSeguidos(@Param("id") Long id);

    @Modifying
    @Query("update Seguimiento s set s.estado = ACEPTADO where s.seguido.id = :id")
    void aceptarTodas(@Param("id") Long id);

    /** Primero los @usuario que empiezan por lo escrito. El texto llega con sus comodines escapados con "!". */
    @Query("select a from Usuario a where a.id <> :mira and " + ACTIVO_A + SIN_BLOQUEO
            + "and (a.nombreUsuario like concat('%', :texto, '%') escape '!' or lower(a.nombre) like concat('%', :texto, '%') escape '!') "
            + "order by case when a.nombreUsuario like concat(:texto, '%') escape '!' then 0 else 1 end, a.nombreUsuario")
    List<Usuario> buscar(@Param("texto") String texto, @Param("mira") Long mira, Limit limite);

    @Query("select a from MeGusta g join g.usuario a where g.publicacion.id = :publicacion and " + ACTIVO_A + SIN_BLOQUEO + "order by g.id desc")
    List<Usuario> aQuienGusta(@Param("publicacion") Long publicacion, @Param("mira") Long mira);
}
