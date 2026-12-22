package com.futmaneger.application.evento;

import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;

public record MetaAvaliadaEvent(Long tecnicoId, Long clubeId, String clubeNome, Long temporadaId,
                                String campeonato, AlvoMeta alvo, boolean cumprida) {
}