package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.ParticipanteEliminadoEvent;
import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.RodadaConcluidaEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.evento.TemporadaFinalizadaEvent;
import com.futmaneger.application.usecase.financeiro.EndividamentoService;
import com.futmaneger.application.usecase.vinculo.DesvincularTecnicoDoClubeUseCase;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Avalia as regras na mesma transacao do fato que as originou, aplica os impactos na
 * confianca e demite o tecnico quando ela chega a zero.
 */
@Service
public class AvaliadorDemissaoService {

    private static final Logger log = LoggerFactory.getLogger(AvaliadorDemissaoService.class);

    private final List<RegraDemissao> regras;
    private final ClubeJpaRepository clubeRepository;
    private final EdicaoCampeonatoRepository edicaoRepository;
    private final ClubeParticipanteRepository participanteRepository;
    private final AvaliadorMetaGeralService avaliadorMetaGeral;
    private final TemporadaJpaRepository temporadaRepository;
    private final EndividamentoService endividamentoService;
    private final ConfiancaService confiancaService;
    private final DesvincularTecnicoDoClubeUseCase desvincularUseCase;
    private final ApplicationEventPublisher publisher;

    public AvaliadorDemissaoService(List<RegraDemissao> regras, ClubeJpaRepository clubeRepository,
                                    EdicaoCampeonatoRepository edicaoRepository,
                                    ClubeParticipanteRepository participanteRepository,
                                    AvaliadorMetaGeralService avaliadorMetaGeral,
                                    TemporadaJpaRepository temporadaRepository,
                                    EndividamentoService endividamentoService,
                                    ConfiancaService confiancaService,
                                    DesvincularTecnicoDoClubeUseCase desvincularUseCase,
                                    ApplicationEventPublisher publisher) {
        this.regras = regras;
        this.clubeRepository = clubeRepository;
        this.edicaoRepository = edicaoRepository;
        this.participanteRepository = participanteRepository;
        this.avaliadorMetaGeral = avaliadorMetaGeral;
        this.temporadaRepository = temporadaRepository;
        this.endividamentoService = endividamentoService;
        this.confiancaService = confiancaService;
        this.desvincularUseCase = desvincularUseCase;
        this.publisher = publisher;
    }

    @EventListener
    @Transactional
    public void aoConcluirRodada(RodadaConcluidaEvent evento) {
        Long temporadaId = temporadaAtual();
        for (Long clubeId : evento.clubeIds()) {
            comTecnico(clubeId).ifPresent(clube -> isolado(clube, () -> {
                ContextoAvaliacao ctx = new ContextoAvaliacao(evento.edicaoId(), evento.rodadaNumero(),
                        temporadaId, null, null, null, null, () -> endividamentoService.calcular(clube));
                avaliar(clube, ctx);
            }));
        }
    }

    @EventListener
    @Transactional
    public void aoFinalizarPartida(PartidaFinalizadaEvent evento) {
        Long temporadaId = temporadaAtual();
        for (Long clubeId : List.of(evento.mandanteId(), evento.visitanteId())) {
            comTecnico(clubeId).ifPresent(clube -> isolado(clube, () -> {
                confiancaService.registrarJogo(clube.getTecnico().getId(), clube.getId());
                ContextoAvaliacao ctx = new ContextoAvaliacao(evento.edicaoId(), 0, temporadaId, evento, null, null, null,
                        () -> endividamentoService.calcular(clube));
                avaliar(clube, ctx);
            }));
        }
    }

    @EventListener
    @Transactional
    public void aoEncerrarEdicao(EdicaoEncerradaEvent evento) {
        Long temporadaId = temporadaAtual();
        edicaoRepository.findById(evento.edicaoId()).ifPresent(edicao ->
                participanteRepository.findByEdicao(edicao).forEach(p ->
                        comTecnico(p.getClube().getId()).ifPresent(clube -> isolado(clube, () -> {
                            ContextoAvaliacao ctx = new ContextoAvaliacao(evento.edicaoId(), 0, temporadaId,
                                    null, evento, null, null, () -> endividamentoService.calcular(clube));
                            avaliar(clube, ctx);
                        }))));
    }

    @EventListener
    @Transactional
    public void aoEliminarParticipante(ParticipanteEliminadoEvent evento) {
        Long temporadaId = temporadaAtual();
        comTecnico(evento.clubeId()).ifPresent(clube -> isolado(clube, () -> {
            ContextoAvaliacao ctx = new ContextoAvaliacao(evento.edicaoId(), 0, temporadaId, null, null, null,
                    evento, () -> endividamentoService.calcular(clube));
            avaliar(clube, ctx);
        }));
    }

    @EventListener
    @Transactional
    public void aoFinalizarTemporada(TemporadaFinalizadaEvent evento) {
        for (Long clubeId : avaliadorMetaGeral.clubesComMetaAberta(evento.temporadaId())) {
            comTecnico(clubeId).ifPresent(clube -> isolado(clube, () -> {
                ContextoAvaliacao ctx = new ContextoAvaliacao(null, 0, evento.temporadaId(), null, null,
                        evento, null, () -> endividamentoService.calcular(clube));
                avaliar(clube, ctx);
            }));
        }
    }

    /**
     * Uma falha ao avaliar um clube nao pode desfazer a partida, a rodada ou a temporada que originou o fato.
     * Por isso o erro e registrado e a simulacao segue. Isso cobre falhas de logica; um erro de persistencia
     * ainda marca a transacao para rollback.
     */
    private void isolado(ClubeEntity clube, Runnable acao) {
        try {
            acao.run();
        } catch (RuntimeException e) {
            log.error("Falha ao avaliar a diretoria do clube {}", clube.getId(), e);
        }
    }

    private Optional<ClubeEntity> comTecnico(Long clubeId) {
        return clubeRepository.findById(clubeId).filter(c -> c.getTecnico() != null);
    }

    private Long temporadaAtual() {
        return temporadaRepository.findFirstByEstadoOrderByAnoDesc(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO)
                .map(TemporadaEntity::getId).orElse(null);
    }

    private void avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        List<ImpactoConfianca> impactos = new ArrayList<>();
        for (RegraDemissao regra : regras) {
            try {
                impactos.addAll(regra.avaliar(clube, ctx));
            } catch (RuntimeException e) {
                log.error("Falha na regra {} para o clube {}", regra.getClass().getSimpleName(), clube.getId(), e);
            }
        }
        if (impactos.isEmpty()) {
            return;
        }
        ConfiancaService.Resultado r = confiancaService.aplicar(clube, ctx.temporadaId(), impactos);
        if (r.valor() <= 0) {
            r.aplicados().stream().min(Comparator.comparingInt(ImpactoConfianca::valor))
                    .ifPresent(causa -> demitir(clube, ctx, causa, r.valor()));
        }
    }

    private void demitir(ClubeEntity clube, ContextoAvaliacao ctx, ImpactoConfianca causa, int confianca) {
        Long tecnicoId = clube.getTecnico().getId();
        if (!desvincularUseCase.desvincularSeVinculado(clube.getId(), tecnicoId)) {
            return;
        }
        BigDecimal divida = null;
        BigDecimal limite = null;
        if (causa.motivo().startsWith("DIVIDA")) {
            divida = ctx.endividamento().divida();
            limite = ctx.endividamento().limite();
        }
        publisher.publishEvent(new TecnicoDemitidoEvent(tecnicoId, clube.getId(), clube.getNome(),
                ctx.temporadaId(), divida, limite, causa.motivo(), confianca));
    }
}
