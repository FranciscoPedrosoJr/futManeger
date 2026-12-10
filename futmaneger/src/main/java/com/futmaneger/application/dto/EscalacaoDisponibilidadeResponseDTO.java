package com.futmaneger.application.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Disponibilidade do elenco para cada formação permitida")
public record EscalacaoDisponibilidadeResponseDTO(
        @Schema(
                required = true,
                allowableValues = {ESCALAVEL, BUSCAR_REFORCOS}
        )
        String situacao,
        @Schema(required = true, minimum = "0")
        int totalJogadores,
        @Schema(required = true, minimum = "17", maximum = "17")
        int minimoJogadores,
        @Schema(required = true)
        ElencoPorSetor elenco,
        @Schema(
                required = true,
                allowableValues = {"4-4-2", "4-3-3", "3-5-2"}
        )
        String formacaoRecomendada,
        @ArraySchema(
                arraySchema = @Schema(required = true),
                schema = @Schema(implementation = FormacaoDisponibilidade.class),
                minItems = 3,
                maxItems = 3,
                uniqueItems = true
        )
        List<FormacaoDisponibilidade> formacoes
) {
    public static final String ESCALAVEL = "ESCALAVEL";
    public static final String BUSCAR_REFORCOS = "BUSCAR_REFORCOS";

    public record ElencoPorSetor(
            @Schema(required = true, minimum = "0") int goleiros,
            @Schema(required = true, minimum = "0") int defensores,
            @Schema(required = true, minimum = "0") int meioCampistas,
            @Schema(required = true, minimum = "0") int atacantes,
            @Schema(required = true, minimum = "0") int posicoesDesconhecidas
    ) {
    }

    /**
     * Jogadores que faltam para a formação ser escalável. Todos os campos
     * são 0 quando a formação é viável.
     */
    public record FormacaoDisponibilidade(
            @Schema(
                    required = true,
                    allowableValues = {"4-4-2", "4-3-3", "3-5-2"}
            )
            String formacao,
            @Schema(required = true)
            boolean viavel,
            @Schema(required = true, minimum = "0") int faltamGoleiros,
            @Schema(required = true, minimum = "0") int faltamDefensores,
            @Schema(required = true, minimum = "0") int faltamMeioCampistas,
            @Schema(required = true, minimum = "0") int faltamAtacantes,
            @Schema(required = true, minimum = "0") int faltamReservas
    ) {
    }
}
