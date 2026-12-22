package com.futmaneger.application.usecase.diretoria;

/**
 * Variacao de confianca produzida por uma regra.
 * {@code demissaoDireta} existe so na etapa 1 do desenho, ate o medidor de confianca (etapa 2) substitui-la.
 */
public record ImpactoConfianca(int valor, String motivo, String descricao, String chaveOrigem,
                               boolean demissaoDireta) {
}