package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.DemissaoTecnicoEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemissaoTecnicoRepository extends JpaRepository<DemissaoTecnicoEntity, Long> {
    Optional<DemissaoTecnicoEntity> findFirstByTecnicoIdAndPendenteTrueOrderByIdDesc(Long tecnicoId);

    List<DemissaoTecnicoEntity> findByTecnicoIdAndPendenteTrue(Long tecnicoId);

    List<DemissaoTecnicoEntity> findByTecnicoIdAndTemporadaId(Long tecnicoId, Long temporadaId);
}