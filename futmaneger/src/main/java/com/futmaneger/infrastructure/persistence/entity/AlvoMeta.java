package com.futmaneger.infrastructure.persistence.entity;

/** Objetivo de uma meta de campeonato. Os tres primeiros valem para pontos corridos, os demais para mata-mata. */
public enum AlvoMeta {
    TITULO("conquistar o título"),
    TOP_4("terminar entre os quatro primeiros"),
    MEIO_TABELA("terminar na metade de cima da tabela"),
    EVITAR_ZONA_BAIXA("evitar a parte de baixo da tabela"),
    SEMIFINAL("chegar à semifinal"),
    QUARTAS("chegar às quartas de final"),
    PRIMEIRA_FASE("passar da primeira fase");

    private final String descricao;

    AlvoMeta(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}