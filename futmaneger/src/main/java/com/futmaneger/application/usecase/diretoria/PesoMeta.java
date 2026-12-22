package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;

/** Peso da meta no medidor de confianca, derivado da abrangencia do campeonato. */
public final class PesoMeta {

    private PesoMeta() {
    }

    public static int de(AbrangenciaCampeonato abrangencia) {
        if (abrangencia == null) {
            return 1;
        }
        return switch (abrangencia) {
            case ESTADUAL -> 1;
            case COPA_NACIONAL -> 2;
            case NACIONAL, CONTINENTAL, COPA_INTERNACIONAL, CAMPEONATO_SELECOES -> 3;
            case MUNDIAL, COPA_DO_MUNDO -> 4;
        };
    }
}