package com.futmaneger.application.usecase.escalacao;

import java.util.Locale;

enum SetorTatico {
    GOLEIRO,
    DEFENSOR,
    MEIO_CAMPO,
    ATACANTE,
    DESCONHECIDO;

    static SetorTatico de(String posicao) {
        if (posicao == null) {
            return DESCONHECIDO;
        }
        return switch (posicao.trim().toUpperCase(Locale.ROOT)) {
            case "GOLEIRO" -> GOLEIRO;
            case "ZAGUEIRO", "LATERAL" -> DEFENSOR;
            case "MEIO_CAMPO" -> MEIO_CAMPO;
            case "ATACANTE" -> ATACANTE;
            default -> DESCONHECIDO;
        };
    }
}
