package com.futmaneger.application.evento;

/** Publicado quando um clube perde a vaga no mata-mata (fim da fase de grupos ou derrota num confronto). */
public record ParticipanteEliminadoEvent(Long edicaoId, Long clubeId) {
}