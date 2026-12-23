package com.futmaneger.infrastructure.persistence.entity;

public enum TipoMetaGeral {
    ELENCO("melhorar a força do elenco"),
    ARRECADACAO("aumentar a arrecadação do clube");

    private final String descricao;

    TipoMetaGeral(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}