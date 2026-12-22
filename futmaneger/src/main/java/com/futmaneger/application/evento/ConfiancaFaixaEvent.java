package com.futmaneger.application.evento;

import com.futmaneger.infrastructure.persistence.entity.FaixaConfianca;

/** Publicado quando a confianca entra numa faixa pior que a ultima notificada. */
public record ConfiancaFaixaEvent(Long tecnicoId, Long clubeId, String clubeNome, Long temporadaId,
                                  FaixaConfianca faixa, int confianca) {
}