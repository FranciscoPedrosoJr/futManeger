package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.HistoricoConfiancaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoConfiancaRepository extends JpaRepository<HistoricoConfiancaEntity, Long> {
    boolean existsByTecnicoIdAndClubeIdAndChaveOrigem(Long tecnicoId, Long clubeId, String chaveOrigem);

    List<HistoricoConfiancaEntity> findByTecnicoIdAndClubeIdOrderByIdDesc(Long tecnicoId, Long clubeId);

    void deleteByTecnicoIdAndClubeId(Long tecnicoId, Long clubeId);
}