package com.futmaneger.application.dto;

import java.math.BigDecimal;

public record AtualizarClubeResponseDTO(
        Long id,
        String nome,
        String estado,
        String pais,
        BigDecimal saldo,
        Long tecnicoId
) {
}
