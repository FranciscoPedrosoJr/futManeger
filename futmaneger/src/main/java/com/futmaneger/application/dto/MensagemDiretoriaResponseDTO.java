package com.futmaneger.application.dto;

import com.futmaneger.infrastructure.persistence.entity.TipoMensagemDiretoria;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MensagemDiretoriaResponseDTO(Long id, TipoMensagemDiretoria tipo, String titulo, String texto,
                                           Long clubeId, Long temporadaId, BigDecimal divida,
                                           BigDecimal limiteDivida, Integer confianca, LocalDateTime criadaEm,
                                           boolean lida) {
}