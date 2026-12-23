package com.futmaneger.application.dto;

import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TipoMetaGeral;
import java.math.BigDecimal;
import java.util.List;

/** Metas do clube atual do tecnico na temporada em andamento. {@code geral} e null quando nao ha meta geral. */
public record MetasDiretoriaResponseDTO(Long clubeId, String clubeNome, Long temporadaId,
                                        List<MetaCampeonato> campeonatos, MetaGeral geral) {

    public record MetaCampeonato(Long id, Long edicaoId, String campeonato, AlvoMeta alvo, String descricao,
                                 StatusMeta status, int peso, double forcaMedia, int posicaoForca,
                                 int tamanhoCampo) {
    }

    public record MetaGeral(Long id, TipoMetaGeral tipo, String descricao, StatusMeta status,
                            BigDecimal valorBase, BigDecimal valorAlvo) {
    }
}