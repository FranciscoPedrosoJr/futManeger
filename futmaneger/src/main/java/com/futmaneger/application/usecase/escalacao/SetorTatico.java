package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.domain.entity.PosicaoJogador;

enum SetorTatico {
    GOLEIRO,
    DEFENSOR,
    MEIO_CAMPO,
    ATACANTE,
    DESCONHECIDO;

    static SetorTatico de(String posicao) {
        return PosicaoJogador.de(posicao)
                .map(valor -> switch (valor) {
                    case GOLEIRO -> GOLEIRO;
                    case ZAGUEIRO, LATERAL -> DEFENSOR;
                    case MEIO_CAMPO -> MEIO_CAMPO;
                    case ATACANTE -> ATACANTE;
                })
                .orElse(DESCONHECIDO);
    }
}
