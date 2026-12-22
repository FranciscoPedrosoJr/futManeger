package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.RodadaConcluidaEvent;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class DiretoriaEventosPublisher {

    private final ApplicationEventPublisher publisher;
    private final ClubeParticipanteRepository participanteRepository;

    public DiretoriaEventosPublisher(ApplicationEventPublisher publisher,
                                     ClubeParticipanteRepository participanteRepository) {
        this.publisher = publisher;
        this.participanteRepository = participanteRepository;
    }

    public void rodadaConcluida(EdicaoCampeonatoEntity edicao, int rodadaNumero) {
        Set<Long> clubeIds = participanteRepository.findByEdicao(edicao).stream()
                .map(ClubeParticipanteEntity::getClube)
                .map(c -> c.getId())
                .collect(Collectors.toSet());
        publisher.publishEvent(new RodadaConcluidaEvent(edicao.getId(), rodadaNumero, clubeIds));
    }
}