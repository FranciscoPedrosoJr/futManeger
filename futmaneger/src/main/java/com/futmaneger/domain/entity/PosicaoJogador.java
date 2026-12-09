package com.futmaneger.domain.entity;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Vocabulário canônico das posições de um jogador.
 */
public enum PosicaoJogador {
    GOLEIRO,
    ZAGUEIRO,
    LATERAL,
    MEIO_CAMPO,
    ATACANTE;

    public static Optional<PosicaoJogador> de(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(posicao -> posicao.name().equals(normalizado))
                .findFirst();
    }

    public static String nomesPermitidos() {
        return Arrays.stream(values())
                .map(Enum::name)
                .collect(Collectors.joining(", "));
    }
}
