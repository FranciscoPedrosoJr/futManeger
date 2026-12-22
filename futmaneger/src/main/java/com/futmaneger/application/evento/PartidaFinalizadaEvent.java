package com.futmaneger.application.evento;

/** Publicado depois que o resultado de uma partida (normal ou de mata-mata) foi gravado. */
public record PartidaFinalizadaEvent(Long partidaId, boolean mataMata, Long edicaoId,
                                     Long mandanteId, Long visitanteId,
                                     int golsMandante, int golsVisitante) {
}