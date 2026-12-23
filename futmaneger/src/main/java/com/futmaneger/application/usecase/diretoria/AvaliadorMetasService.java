package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.MetaAvaliadaEvent;
import com.futmaneger.application.evento.ParticipanteEliminadoEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TabelaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avalia as metas de campeonato quando a edicao termina. */
@Service
public class AvaliadorMetasService {

    private final MetaCampeonatoRepository metaRepository;
    private final EdicaoCampeonatoRepository edicaoRepository;
    private final TabelaCampeonatoRepository tabelaRepository;
    private final PartidaMataMataRepository mataMataRepository;
    private final FaseCampeonatoRepository faseRepository;
    private final DiretoriaProperties props;
    private final ApplicationEventPublisher publisher;

    public AvaliadorMetasService(MetaCampeonatoRepository metaRepository,
                                 EdicaoCampeonatoRepository edicaoRepository,
                                 TabelaCampeonatoRepository tabelaRepository,
                                 PartidaMataMataRepository mataMataRepository,
                                 FaseCampeonatoRepository faseRepository,
                                 DiretoriaProperties props, ApplicationEventPublisher publisher) {
        this.metaRepository = metaRepository;
        this.edicaoRepository = edicaoRepository;
        this.tabelaRepository = tabelaRepository;
        this.mataMataRepository = mataMataRepository;
        this.faseRepository = faseRepository;
        this.props = props;
        this.publisher = publisher;
    }

    /** Fecha as metas em andamento do clube na edicao e devolve o impacto de cada uma na confianca. */
    @Transactional
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, EdicaoEncerradaEvent evento) {
        return fechar(clube, evento.edicaoId(), clube.getId().equals(evento.campeaoId()));
    }

    /**
     * Clube eliminado do mata-mata: o resultado final dele ja esta definido, entao as metas abertas
     * sao fechadas agora, sem esperar o fim da edicao.
     */
    @Transactional
    public List<ImpactoConfianca> avaliarEliminacao(ClubeEntity clube, ParticipanteEliminadoEvent evento) {
        return fechar(clube, evento.edicaoId(), false);
    }

    private List<ImpactoConfianca> fechar(ClubeEntity clube, Long edicaoId, boolean campeao) {
        List<MetaCampeonatoEntity> metas = metaRepository
                .findByEdicaoIdAndClubeIdAndStatus(edicaoId, clube.getId(), StatusMeta.EM_ANDAMENTO);
        if (metas.isEmpty()) {
            return List.of();
        }
        EdicaoCampeonatoEntity edicao = edicaoRepository.findById(edicaoId).orElse(null);
        if (edicao == null) {
            return List.of();
        }
        List<ImpactoConfianca> impactos = new ArrayList<>();
        for (MetaCampeonatoEntity meta : metas) {
            boolean cumprida = cumprida(meta, edicao, clube.getId(), campeao);
            meta.setStatus(cumprida ? StatusMeta.CUMPRIDA : StatusMeta.FALHOU);
            meta.setAvaliadaEm(LocalDateTime.now());
            metaRepository.save(meta);
            String campeonato = edicao.getCampeonato().getNome();
            publisher.publishEvent(new MetaAvaliadaEvent(meta.getTecnicoId(), clube.getId(), clube.getNome(),
                    meta.getTemporadaId(), campeonato, meta.getAlvo(), cumprida));
            int base = cumprida ? props.getImpactoMetaCumprida() : props.getImpactoMetaFalhou();
            impactos.add(new ImpactoConfianca(base * meta.getPeso(),
                    cumprida ? "META_CUMPRIDA" : "META_FALHOU",
                    campeonato + ": meta de " + meta.getAlvo().getDescricao()
                            + (cumprida ? " cumprida" : " não cumprida"),
                    "META:" + meta.getId()));
        }
        return impactos;
    }

    private boolean cumprida(MetaCampeonatoEntity meta, EdicaoCampeonatoEntity edicao, Long clubeId,
                             boolean campeao) {
        return switch (meta.getAlvo()) {
            case TITULO -> campeao;
            case TOP_4, MEIO_TABELA, EVITAR_ZONA_BAIXA -> campeao || posicaoFinalAceita(meta, edicao, clubeId);
            case SEMIFINAL -> campeao || melhorProfundidade(edicao, clubeId).orElse(Integer.MAX_VALUE) <= 1;
            case QUARTAS -> campeao || melhorProfundidade(edicao, clubeId).orElse(Integer.MAX_VALUE) <= 2;
            case PRIMEIRA_FASE -> campeao || passouPrimeiraFase(meta, edicao, clubeId);
        };
    }
    private boolean posicaoFinalAceita(MetaCampeonatoEntity meta, EdicaoCampeonatoEntity edicao, Long clubeId) {
        List<TabelaCampeonatoEntity> tabela =
                tabelaRepository.findByEdicaoOrderByPontosDescSaldoGolsDescGolsProDesc(edicao);
        int n = tabela.size();
        int posicao = 0;
        for (int i = 0; i < n; i++) {
            if (tabela.get(i).getClube().getId().equals(clubeId)) {
                posicao = i + 1;
                break;
            }
        }
        if (posicao == 0) {
            return false;
        }
        int limite = switch (meta.getAlvo()) {
            case TOP_4 -> Math.min(props.getTopPontosCorridos(), n);
            case MEIO_TABELA -> (int) Math.ceil(n * props.getFracaoMeioTabela());
            default -> n - (int) Math.floor(n * props.getFracaoZonaBaixa());
        };
        return posicao <= limite;
    }

    private boolean passouPrimeiraFase(MetaCampeonatoEntity meta, EdicaoCampeonatoEntity edicao, Long clubeId) {
        OptionalInt melhor = melhorProfundidade(edicao, clubeId);
        if (melhor.isEmpty()) {
            return false;
        }
        Integer entrada = meta.getProfundidadeEntrada();
        return entrada == null || melhor.getAsInt() < entrada;
    }

    /** Menor distancia ate a final entre as fases em que o clube jogou (0 e a final). Vazio se nao jogou mata-mata. */
    private OptionalInt melhorProfundidade(EdicaoCampeonatoEntity edicao, Long clubeId) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        int melhor = Integer.MAX_VALUE;
        for (PartidaMataMataEntity p : mataMataRepository.findByEdicaoId(edicao.getId())) {
            if (!clubeId.equals(p.getClubeA().getId()) && !clubeId.equals(p.getClubeB().getId())) {
                continue;
            }
            Integer profundidade = profundidade(p, fases);
            if (profundidade != null) {
                melhor = Math.min(melhor, profundidade);
            }
        }
        return melhor == Integer.MAX_VALUE ? OptionalInt.empty() : OptionalInt.of(melhor);
    }

    private Integer profundidade(PartidaMataMataEntity partida, List<FaseCampeonatoEntity> fases) {
        if (partida.getOrdemFase() != null) {
            for (int i = 0; i < fases.size(); i++) {
                if (fases.get(i).getOrdem() == partida.getOrdemFase()) {
                    return fases.size() - 1 - i;
                }
            }
            return null;
        }
        if (partida.getFase() != null) {
            return PartidaMataMataEntity.FaseMataMata.FINAL.ordinal() - partida.getFase().ordinal();
        }
        return null;
    }
}
