package com.futmaneger.application.evento;

import com.futmaneger.infrastructure.persistence.entity.TipoMetaGeral;

public record MetaGeralAvaliadaEvent(Long tecnicoId, Long clubeId, String clubeNome, Long temporadaId,
                                     TipoMetaGeral tipo, boolean cumprida) {
}