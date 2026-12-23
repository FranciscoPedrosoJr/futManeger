package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.MetaGeralEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetaGeralRepository extends JpaRepository<MetaGeralEntity, Long> {
    boolean existsByTecnicoIdAndClubeIdAndTemporadaId(Long tecnicoId, Long clubeId, Long temporadaId);

    Optional<MetaGeralEntity> findByTecnicoIdAndClubeIdAndTemporadaId(Long tecnicoId, Long clubeId, Long temporadaId);

    List<MetaGeralEntity> findByTemporadaIdAndStatus(Long temporadaId, StatusMeta status);

    List<MetaGeralEntity> findByTecnicoIdAndStatus(Long tecnicoId, StatusMeta status);
}