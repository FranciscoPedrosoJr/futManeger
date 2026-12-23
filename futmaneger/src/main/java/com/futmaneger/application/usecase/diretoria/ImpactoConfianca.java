package com.futmaneger.application.usecase.diretoria;

/** Variacao de confianca produzida por uma regra. A chave de origem e unica por tecnico/clube. */
public record ImpactoConfianca(int valor, String motivo, String descricao, String chaveOrigem) {
}