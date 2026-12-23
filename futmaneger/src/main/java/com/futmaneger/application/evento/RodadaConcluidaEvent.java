package com.futmaneger.application.evento;

import java.util.Set;

/** Publicado ao concluir uma rodada, depois da cobranca de salarios. */
public record RodadaConcluidaEvent(Long edicaoId, int rodadaNumero, Set<Long> clubeIds) {
}