package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.MetaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetaCampeonatoRepository extends JpaRepository<MetaCampeonatoEntity, Long> {
    boolean existsByTecnicoIdAndClubeIdAndEdicaoId(Long tecnicoId, Long clubeId, Long edicaoId);

    List<MetaCampeonatoEntity> findByEdicaoIdAndClubeIdAndStatus(Long edicaoId, Long clubeId, StatusMeta status);

    List<MetaCampeonatoEntity> findByTecnicoIdAndClubeIdAndTemporadaIdAndStatusNot(
            Long tecnicoId, Long clubeId, Long temporadaId, StatusMeta status);

    List<MetaCampeonatoEntity> findByTecnicoIdAndStatus(Long tecnicoId, StatusMeta status);
}