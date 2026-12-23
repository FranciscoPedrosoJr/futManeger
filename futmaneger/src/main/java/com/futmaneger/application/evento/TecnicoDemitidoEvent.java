package com.futmaneger.application.evento;

import java.math.BigDecimal;

/**
 * Publicado depois que o tecnico e desvinculado do clube. Carrega os dados necessarios
 * porque, apos o desvinculo, clube.getTecnico() e null. Divida e limite so vem preenchidos
 * quando o motivo da demissao e a divida.
 */
public record TecnicoDemitidoEvent(Long tecnicoId, Long clubeId, String clubeNome, Long temporadaId,
                                   BigDecimal divida, BigDecimal limiteDivida, String motivo, int confianca) {
}