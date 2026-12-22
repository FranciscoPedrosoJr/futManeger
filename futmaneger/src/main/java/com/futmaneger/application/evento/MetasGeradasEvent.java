package com.futmaneger.application.evento;

import java.util.List;

/** {@code linhas} traz uma descricao legivel por meta, no formato "Campeonato: objetivo". */
public record MetasGeradasEvent(Long tecnicoId, Long clubeId, String clubeNome, Long temporadaId,
                                List<String> linhas) {
}