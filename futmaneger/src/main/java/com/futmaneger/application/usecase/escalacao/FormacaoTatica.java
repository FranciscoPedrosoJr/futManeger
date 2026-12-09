package com.futmaneger.application.usecase.escalacao;

import java.util.Arrays;
import java.util.Optional;

/**
 * Formações aceitas na escalação. Cada formação define quantos titulares
 * de cada setor são exigidos, além de 1 goleiro.
 */
public enum FormacaoTatica {
    F_4_4_2("4-4-2", 4, 4, 2),
    F_4_3_3("4-3-3", 4, 3, 3),
    F_3_5_2("3-5-2", 3, 5, 2);

    public static final int TOTAL_TITULARES = 11;
    public static final int TOTAL_RESERVAS = 6;

    private final String descricao;
    private final int defensores;
    private final int meioCampistas;
    private final int atacantes;

    FormacaoTatica(String descricao, int defensores, int meioCampistas, int atacantes) {
        this.descricao = descricao;
        this.defensores = defensores;
        this.meioCampistas = meioCampistas;
        this.atacantes = atacantes;
    }

    public static Optional<FormacaoTatica> de(String valor) {
        if (valor == null) {
            return Optional.empty();
        }
        String normalizado = valor.trim();
        return Arrays.stream(values())
                .filter(formacao -> formacao.descricao.equals(normalizado))
                .findFirst();
    }

    public String getDescricao() {
        return descricao;
    }

    public int getGoleiros() {
        return 1;
    }

    public int getDefensores() {
        return defensores;
    }

    public int getMeioCampistas() {
        return meioCampistas;
    }

    public int getAtacantes() {
        return atacantes;
    }

    public static String descricoesPermitidas() {
        return String.join(", ", Arrays.stream(values()).map(FormacaoTatica::getDescricao).toList());
    }
}
