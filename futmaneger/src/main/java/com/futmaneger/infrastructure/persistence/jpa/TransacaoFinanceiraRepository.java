package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransacaoFinanceiraRepository extends JpaRepository<TransacaoFinanceiraEntity, UUID> {

    List<TransacaoFinanceiraEntity> findByClubeIdOrderByDataDesc(Long clubeId);

    List<TransacaoFinanceiraEntity> findByClubeIdOrderByDataAsc(Long clubeId);

    /** Soma das transacoes positivas do clube na temporada (arrecadacao). */
    @Query("SELECT COALESCE(SUM(t.valor), 0) FROM TransacaoFinanceiraEntity t "
            + "WHERE t.clubeId = :clubeId AND t.temporadaId = :temporadaId AND t.valor > 0")
    java.math.BigDecimal somarReceitas(@Param("clubeId") Long clubeId, @Param("temporadaId") Long temporadaId);
}