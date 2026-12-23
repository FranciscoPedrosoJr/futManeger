package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.ConfiancaTecnicoEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiancaTecnicoRepository extends JpaRepository<ConfiancaTecnicoEntity, Long> {
    Optional<ConfiancaTecnicoEntity> findByTecnicoIdAndClubeId(Long tecnicoId, Long clubeId);

    void deleteByTecnicoIdAndClubeId(Long tecnicoId, Long clubeId);
}