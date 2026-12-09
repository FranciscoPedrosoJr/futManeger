package com.futmaneger.domain.entity;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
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

    /**
     * Apelidos inequívocos de dados cadastrados antes de a posição ser padronizada.
     * Valores ambíguos (por exemplo VOLANTE ou PONTA) ficam de fora de propósito.
     */
    private static final Map<String, PosicaoJogador> APELIDOS_LEGADOS = Map.ofEntries(
            Map.entry("GOL", GOLEIRO),
            Map.entry("ZAG", ZAGUEIRO),
            Map.entry("ZAGUEIRO_CENTRAL", ZAGUEIRO),
            Map.entry("LAT", LATERAL),
            Map.entry("LATERAL_DIREITO", LATERAL),
            Map.entry("LATERAL_ESQUERDO", LATERAL),
            Map.entry("MEIA", MEIO_CAMPO),
            Map.entry("MEIO", MEIO_CAMPO),
            Map.entry("MEIOCAMPO", MEIO_CAMPO),
            Map.entry("MEIO_CAMPISTA", MEIO_CAMPO),
            Map.entry("MEIOCAMPISTA", MEIO_CAMPO),
            Map.entry("ATA", ATACANTE)
    );

    public static Optional<PosicaoJogador> de(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(posicao -> posicao.name().equals(normalizado))
                .findFirst();
    }

    /**
     * Converte uma posição gravada antes da padronização. Ignora acentos, caixa,
     * espaços e hífens e aceita apenas apelidos inequívocos.
     */
    public static Optional<PosicaoJogador> deLegado(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        String semAcentos = Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String chave = semAcentos.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        Optional<PosicaoJogador> canonica = de(chave);
        if (canonica.isPresent()) {
            return canonica;
        }
        return Optional.ofNullable(APELIDOS_LEGADOS.get(chave));
    }

    public static String nomesPermitidos() {
        return Arrays.stream(values())
                .map(Enum::name)
                .collect(Collectors.joining(", "));
    }
}
