package com.futmaneger.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record AtualizarJogadorRequestDTO(
        String nome,
        @Schema(
                description = "Posição canônica; caixa e espaços são normalizados",
                allowableValues = {"GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "ATACANTE"}
        )
        String posicao,
        Integer forca,
        Boolean diferenciado,
        Boolean identificacaoComClube,
        BigDecimal valorMercado,
        Long clubeId
) {}

