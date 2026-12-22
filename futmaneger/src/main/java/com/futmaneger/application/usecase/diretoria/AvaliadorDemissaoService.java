package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.application.evento.RodadaConcluidaEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.usecase.financeiro.EndividamentoService;
import com.futmaneger.application.usecase.vinculo.DesvincularTecnicoDoClubeUseCase;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avalia as regras de demissao na mesma transacao do fato que as originou. */
@Service
public class AvaliadorDemissaoService {

    private static final Logger log = LoggerFactory.getLogger(AvaliadorDemissaoService.class);

    private final List<RegraDemissao> regras;
    private final ClubeJpaRepository clubeRepository;
    private final TemporadaJpaRepository temporadaRepository;
    private final EndividamentoService endividamentoService;
    private final DesvincularTecnicoDoClubeUseCase desvincularUseCase;
    private final ApplicationEventPublisher publisher;

    public AvaliadorDemissaoService(List<RegraDemissao> regras, ClubeJpaRepository clubeRepository,
                                    TemporadaJpaRepository temporadaRepository,
                                    EndividamentoService endividamentoService,
                                    DesvincularTecnicoDoClubeUseCase desvincularUseCase,
                                    ApplicationEventPublisher publisher) {
        this.regras = regras;
        this.clubeRepository = clubeRepository;
        this.temporadaRepository = temporadaRepository;
        this.endividamentoService = endividamentoService;
        this.desvincularUseCase = desvincularUseCase;
        this.publisher = publisher;
    }

    @EventListener
    @Transactional
    public void aoConcluirRodada(RodadaConcluidaEvent evento) {
        Long temporadaId = temporadaRepository
                .findFirstByEstadoOrderByAnoDesc(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO)
                .map(TemporadaEntity::getId).orElse(null);
        for (Long clubeId : evento.clubeIds()) {
            clubeRepository.findById(clubeId)
                    .filter(c -> c.getTecnico() != null)
                    .ifPresent(c -> avaliarClube(c, evento, temporadaId));
        }
    }

    private void avaliarClube(ClubeEntity clube, RodadaConcluidaEvent evento, Long temporadaId) {
        Endividamento endividamento = endividamentoService.calcular(clube);
        ContextoAvaliacao ctx = new ContextoAvaliacao(evento.edicaoId(), evento.rodadaNumero(),
                temporadaId, endividamento);
        List<ImpactoConfianca> impactos = new ArrayList<>();
        for (RegraDemissao regra : regras) {
            try {
                impactos.addAll(regra.avaliar(clube, ctx));
            } catch (RuntimeException e) {
                log.error("Falha na regra {} para o clube {}", regra.getClass().getSimpleName(), clube.getId(), e);
            }
        }
        impactos.stream().filter(ImpactoConfianca::demissaoDireta).findFirst()
                .ifPresent(i -> demitir(clube, ctx, i));
    }

    private void demitir(ClubeEntity clube, ContextoAvaliacao ctx, ImpactoConfianca impacto) {
        Long tecnicoId = clube.getTecnico().getId();
        if (!desvincularUseCase.desvincularSeVinculado(clube.getId(), tecnicoId)) {
            return;
        }
        publisher.publishEvent(new TecnicoDemitidoEvent(tecnicoId, clube.getId(), clube.getNome(),
                ctx.temporadaId(), ctx.endividamento().divida(), ctx.endividamento().limite(),
                impacto.motivo()));
    }
}