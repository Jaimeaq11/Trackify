package com.jaime.trackifybackend.comunidad.repositorios;

import com.jaime.trackifybackend.comunidad.modelos.Denuncia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DenunciaRepository extends JpaRepository<Denuncia, Long> {

    List<Denuncia> findByEstadoOrderByIdDesc(Denuncia.Estado estado);

    List<Denuncia> findByEstadoAndPublicacionId(Denuncia.Estado estado, Long publicacionId);

    List<Denuncia> findByEstadoAndDenunciadoId(Denuncia.Estado estado, Long denunciadoId);

    boolean existsByDenuncianteIdAndPublicacionId(Long denunciante, Long publicacionId);

    boolean existsByDenuncianteIdAndDenunciadoIdAndPublicacionIdIsNullAndEstado(Long denunciante, Long denunciado, Denuncia.Estado estado);
}
