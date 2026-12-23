package com.futmaneger.application.dto;

import com.futmaneger.infrastructure.persistence.entity.FaixaConfianca;
import java.time.LocalDateTime;
import java.util.List;

/** Confianca atual da diretoria no tecnico, com o historico de variacoes (mais recentes primeiro). */
public record ConfiancaResponseDTO(Long clubeId, String clubeNome, int valor, FaixaConfianca faixa,
                                   boolean emCarencia, int jogosDesdeVinculo, List<Variacao> historico) {

    public record Variacao(int impacto, int confiancaResultante, String motivo, String descricao,
                           LocalDateTime criadoEm) {
    }
}