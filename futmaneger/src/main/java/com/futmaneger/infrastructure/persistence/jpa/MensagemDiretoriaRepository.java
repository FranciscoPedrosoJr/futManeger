package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensagemDiretoriaRepository extends JpaRepository<MensagemDiretoriaEntity, Long> {
    List<MensagemDiretoriaEntity> findByTecnicoIdOrderByCriadaEmDescIdDesc(Long tecnicoId);

    List<MensagemDiretoriaEntity> findByTecnicoIdAndLidaFalseOrderByCriadaEmDescIdDesc(Long tecnicoId);

    java.util.Optional<MensagemDiretoriaEntity> findByIdAndTecnicoId(Long id, Long tecnicoId);
}