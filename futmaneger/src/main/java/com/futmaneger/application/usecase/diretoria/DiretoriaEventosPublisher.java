package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.ParticipanteEliminadoEvent;
import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.RodadaConcluidaEvent;
import com.futmaneger.domain.entity.PartidaSimulavel;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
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

    public void edicaoEncerrada(EdicaoCampeonatoEntity edicao) {
        publisher.publishEvent(new EdicaoEncerradaEvent(edicao.getId(),
                edicao.getCampeao() == null ? null : edicao.getCampeao().getId(),
                edicao.getVice() == null ? null : edicao.getVice().getId()));
    }

    public void participanteEliminado(Long edicaoId, Long clubeId) {
        publisher.publishEvent(new ParticipanteEliminadoEvent(edicaoId, clubeId));
    }

    public void partidaFinalizada(PartidaSimulavel partida, Long edicaoId, int golsMandante, int golsVisitante) {
        publisher.publishEvent(new PartidaFinalizadaEvent(partida.getId(),
                partida instanceof PartidaMataMataEntity, edicaoId,
                partida.getMandante().getId(), partida.getVisitante().getId(), golsMandante, golsVisitante));
    }
}
