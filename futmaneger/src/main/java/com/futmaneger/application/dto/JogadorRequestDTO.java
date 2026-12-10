package com.futmaneger.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record JogadorRequestDTO(
        String nome,
        @Schema(
                description = "Posição canônica; caixa e espaços são normalizados",
                allowableValues = {"GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "ATACANTE"}
        )
        String posicao,
        int forca,
        boolean diferenciado,
        boolean identificacaoComClube,
        Long clubeId
) {}

