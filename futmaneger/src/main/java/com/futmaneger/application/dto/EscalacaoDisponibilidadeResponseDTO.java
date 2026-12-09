package com.futmaneger.application.dto;

import java.util.List;

public record EscalacaoDisponibilidadeResponseDTO(
        String situacao,
        int totalJogadores,
        int minimoJogadores,
        ElencoPorSetor elenco,
        String formacaoRecomendada,
        List<FormacaoDisponibilidade> formacoes
) {
    public static final String ESCALAVEL = "ESCALAVEL";
    public static final String BUSCAR_REFORCOS = "BUSCAR_REFORCOS";

    public record ElencoPorSetor(
            int goleiros,
            int defensores,
            int meioCampistas,
            int atacantes,
            int posicoesDesconhecidas
    ) {
    }

    /**
     * Jogadores que faltam para a formação ser escalável. Todos os campos
     * são 0 quando a formação é viável.
     */
    public record FormacaoDisponibilidade(
            String formacao,
            boolean viavel,
            int faltamGoleiros,
            int faltamDefensores,
            int faltamMeioCampistas,
            int faltamAtacantes,
            int faltamReservas
    ) {
    }
}
