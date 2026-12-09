package com.futmaneger.application.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Escalação com 17 jogadores distintos; um ID não pode aparecer nas duas listas")
public record EscalacaoRequestDTO(
        @ArraySchema(
                arraySchema = @Schema(
                        description = "Exatamente 11 IDs únicos; nenhum pode aparecer nas reservas",
                        required = true
                ),
                schema = @Schema(type = "integer", format = "int64", nullable = false),
                minItems = 11,
                maxItems = 11,
                uniqueItems = true
        )
        List<Long> titulares,
        @ArraySchema(
                arraySchema = @Schema(
                        description = "Exatamente 6 IDs únicos; nenhum pode aparecer nos titulares",
                        required = true
                ),
                schema = @Schema(type = "integer", format = "int64", nullable = false),
                minItems = 6,
                maxItems = 6,
                uniqueItems = true
        )
        List<Long> reservas,
        @Schema(
                description = "Formação tática; espaços nas extremidades são ignorados",
                allowableValues = {"4-4-2", "4-3-3", "3-5-2"},
                required = true,
                nullable = false
        )
        String formacao
) {
}
