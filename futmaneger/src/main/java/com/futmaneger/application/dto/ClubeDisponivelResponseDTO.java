package com.futmaneger.application.dto;

import java.math.BigDecimal;

/** Clube oferecido ao tecnico demitido. {@code motivo}: DERROTAS_SEGUIDAS, FINANCAS ou LIVRE. */
public record ClubeDisponivelResponseDTO(Long clubeId, String nome, String estado, String pais,
                                         int derrotasSeguidas, String riscoFinanceiro, BigDecimal divida,
                                         String motivo) {
}