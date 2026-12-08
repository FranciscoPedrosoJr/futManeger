package com.futmaneger.application.dto;

import java.math.BigDecimal;

public record ClubeBuscaResponseDTO(
        Long id,
        String nome,
        String estado,
        String pais,
        boolean ehSelecao,
        BigDecimal saldo,
        BigDecimal precoIngresso,
        TecnicoBuscaResponseDTO tecnico,
        Long tecnicoId
) {
}
