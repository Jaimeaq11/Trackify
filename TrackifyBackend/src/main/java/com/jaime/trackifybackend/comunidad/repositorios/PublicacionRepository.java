package com.jaime.trackifybackend.comunidad.repositorios;

import com.jaime.trackifybackend.comunidad.modelos.Publicacion;
import com.jaime.trackifybackend.models.Ruta;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PublicacionRepository extends JpaRepository<Publicacion, Long> {

    /** A quien denuncia una publicación le desaparece. */
    String NO_DENUNCIADA = " and not exists (select 1 from Denuncia d where d.publicacionId = p.id and d.denuncianteId = :mira) ";

    record MotoDeRuta(Long rutaId, String marca, String modelo) {
    }

    record FotoDeRuta(Long rutaId, String url, String miniatura) {
    }

    record Cuenta(Long id, Long total) {
    }

    Optional<Publicacion> findByRuta(Ruta ruta);

    boolean existsByRuta(Ruta ruta);

    /** Las rutas suyas que están publicadas, en una sola consulta para toda la lista. */
    @Query("select p.ruta.id from Publicacion p where p.autor.id = :autor")
    Set<Long> rutasPublicadas(@Param("autor") Long autorId);

    @Query("select p from Publicacion p join fetch p.autor join fetch p.ruta where p.id = :id" + NO_DENUNCIADA)
    Optional<Publicacion> paraVer(@Param("id") Long id, @Param("mira") Long mira);

    /** Las mías y las de quien sigo, de la última publicada a la primera. */
    @Query("select p from Publicacion p join fetch p.autor a join fetch p.ruta where p.id < :antesDe and " + SeguimientoRepository.ACTIVO_A
            + " and (a.id = :mira or exists (select 1 from Seguimiento s where s.seguidor.id = :mira and s.seguido = a and s.estado = ACEPTADO))"
            + NO_DENUNCIADA + "order by p.id desc")
    List<Publicacion> feed(@Param("mira") Long mira, @Param("antesDe") long antesDe, Limit limite);

    @Query("select p from Publicacion p join fetch p.autor a join fetch p.ruta where p.id < :antesDe and a.id = :autor"
            + NO_DENUNCIADA + "order by p.id desc")
    List<Publicacion> deAutor(@Param("autor") Long autor, @Param("mira") Long mira, @Param("antesDe") long antesDe, Limit limite);

    long countByAutorId(Long autorId);

    /** Marca y modelo sueltos: cargar la moto traería también su dispositivo, uno por uno. */
    @Query("select new com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository$MotoDeRuta(r.id, m.marca, m.modelo) "
            + "from Ruta r join r.moto m where r.id in :rutas")
    List<MotoDeRuta> motos(@Param("rutas") Collection<Long> rutas);

    @Query("select new com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository$FotoDeRuta(f.ruta.id, f.url, coalesce(f.miniUrl, f.url)) "
            + "from FotoRuta f where f.ruta.id in :rutas order by f.id")
    List<FotoDeRuta> fotos(@Param("rutas") Collection<Long> rutas);

    @Query("select new com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository$Cuenta(g.publicacion.id, count(g)) "
            + "from MeGusta g where g.publicacion.id in :ids group by g.publicacion.id")
    List<Cuenta> meGusta(@Param("ids") Collection<Long> ids);

    @Query("select g.publicacion.id from MeGusta g where g.publicacion.id in :ids and g.usuario.id = :mira")
    List<Long> meGustanA(@Param("mira") Long mira, @Param("ids") Collection<Long> ids);
}
