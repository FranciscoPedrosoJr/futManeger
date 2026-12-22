package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.MetasGeradasEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.application.evento.TemporadaIniciadaEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ParticipanteFaseRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera metas apenas para clubes com tecnico. A meta e relativa ao campo da edicao: depende da
 * posicao de forca do clube entre os participantes, e o snapshot nunca e recalculado.
 */
@Service
public class GeradorMetasService {

    private record Posicao(double forca, int posicao, int total) { }

    private final MetaCampeonatoRepository metaRepository;
    private final TemporadaJpaRepository temporadaRepository;
    private final ClubeJpaRepository clubeRepository;
    private final ClubeParticipanteRepository participanteRepository;
    private final ParticipanteFaseRepository participanteFaseRepository;
    private final FaseCampeonatoRepository faseRepository;
    private final ForcaClubeService forcaService;
    private final DiretoriaProperties props;
    private final GeradorMetaGeralService geradorMetaGeral;
    private final ApplicationEventPublisher publisher;

    public GeradorMetasService(MetaCampeonatoRepository metaRepository, TemporadaJpaRepository temporadaRepository,
                               ClubeJpaRepository clubeRepository, ClubeParticipanteRepository participanteRepository,
                               ParticipanteFaseRepository participanteFaseRepository,
                               FaseCampeonatoRepository faseRepository, ForcaClubeService forcaService,
                               DiretoriaProperties props, GeradorMetaGeralService geradorMetaGeral,
                               ApplicationEventPublisher publisher) {
        this.metaRepository = metaRepository;
        this.temporadaRepository = temporadaRepository;
        this.clubeRepository = clubeRepository;
        this.participanteRepository = participanteRepository;
        this.participanteFaseRepository = participanteFaseRepository;
        this.faseRepository = faseRepository;
        this.forcaService = forcaService;
        this.props = props;
        this.geradorMetaGeral = geradorMetaGeral;
        this.publisher = publisher;
    }

    @EventListener
    @Transactional
    public void aoIniciarTemporada(TemporadaIniciadaEvent evento) {
        TemporadaEntity temporada = temporadaRepository.findById(evento.temporadaId()).orElse(null);
        if (temporada == null) {
            return;
        }
        Map<Long, ClubeEntity> clubesComTecnico = new LinkedHashMap<>();
        for (EdicaoCampeonatoEntity edicao : temporada.getEdicoes()) {
            for (ClubeParticipanteEntity p : participanteRepository.findByEdicao(edicao)) {
                if (p.getClube().getTecnico() != null) {
                    clubesComTecnico.putIfAbsent(p.getClube().getId(), p.getClube());
                }
            }
        }
        for (ClubeEntity clube : clubesComTecnico.values()) {
            gerarParaClube(clube, temporada, temporada.getEdicoes());
        }
    }

    /** Troca de clube: as metas abertas do tecnico em outros clubes saem e o novo clube recebe as suas. */
    @EventListener
    @Transactional
    public void aoVincular(TecnicoVinculadoEvent evento) {
        cancelarAbertas(evento.tecnicoId(), evento.clubeId());
        TemporadaEntity temporada = temporadaRepository
                .findFirstByEstadoOrderByAnoDesc(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO).orElse(null);
        if (temporada == null) {
            return;
        }
        ClubeEntity clube = clubeRepository.findById(evento.clubeId()).orElse(null);
        if (clube != null && clube.getTecnico() != null) {
            gerarParaClube(clube, temporada, temporada.getEdicoes());
        }
    }

    @EventListener
    @Transactional
    public void aoDemitir(TecnicoDemitidoEvent evento) {
        cancelarAbertas(evento.tecnicoId(), null);
    }

    private void cancelarAbertas(Long tecnicoId, Long clubeIdPreservado) {
        geradorMetaGeral.cancelarAbertas(tecnicoId, clubeIdPreservado);
        for (MetaCampeonatoEntity meta : metaRepository.findByTecnicoIdAndStatus(tecnicoId, StatusMeta.EM_ANDAMENTO)) {
            if (!meta.getClubeId().equals(clubeIdPreservado)) {
                meta.setStatus(StatusMeta.CANCELADA);
                meta.setAvaliadaEm(LocalDateTime.now());
                metaRepository.save(meta);
            }
        }
    }

    private void gerarParaClube(ClubeEntity clube, TemporadaEntity temporada, List<EdicaoCampeonatoEntity> edicoes) {
        Long tecnicoId = clube.getTecnico().getId();
        List<String> linhas = new ArrayList<>();
        for (EdicaoCampeonatoEntity edicao : edicoes) {
            if (edicao.getCampeao() != null
                    || metaRepository.existsByTecnicoIdAndClubeIdAndEdicaoId(tecnicoId, clube.getId(), edicao.getId())) {
                continue;
            }
            Posicao posicao = posicaoDeForca(edicao, clube.getId());
            if (posicao == null) {
                continue;
            }
            MetaCampeonatoEntity meta = criarMeta(edicao, clube, tecnicoId, temporada.getId(), posicao);
            metaRepository.save(meta);
            linhas.add(edicao.getCampeonato().getNome() + ": " + meta.getAlvo().getDescricao());
        }
        geradorMetaGeral.gerar(clube, temporada).ifPresent(linhas::add);
        if (!linhas.isEmpty()) {
            publisher.publishEvent(new MetasGeradasEvent(tecnicoId, clube.getId(), clube.getNome(),
                    temporada.getId(), linhas));
        }
    }

    private MetaCampeonatoEntity criarMeta(EdicaoCampeonatoEntity edicao, ClubeEntity clube, Long tecnicoId,
                                           Long temporadaId, Posicao posicao) {
        CampeonatoEntity campeonato = edicao.getCampeonato();
        boolean mataMata = campeonato.getTipo() == CampeonatoEntity.TipoCampeonato.MATA_MATA;
        Integer profundidadeEntrada = mataMata ? profundidadeDeEntrada(edicao, clube) : null;
        AlvoMeta alvo = ajustarPelaEntrada(alvoDaFaixa(mataMata, posicao), profundidadeEntrada);

        MetaCampeonatoEntity meta = new MetaCampeonatoEntity();
        meta.setTecnicoId(tecnicoId);
        meta.setClubeId(clube.getId());
        meta.setEdicaoId(edicao.getId());
        meta.setTemporadaId(temporadaId);
        meta.setAlvo(alvo);
        meta.setPeso(PesoMeta.de(campeonato.getAbrangencia()));
        meta.setForcaMedia(posicao.forca());
        meta.setPosicaoForca(posicao.posicao());
        meta.setTamanhoCampo(posicao.total());
        meta.setProfundidadeEntrada(profundidadeEntrada);
        return meta;
    }

    private AlvoMeta alvoDaFaixa(boolean mataMata, Posicao posicao) {
        double relativa = (posicao.posicao() - 1) / (double) posicao.total();
        int faixa = relativa < props.getPercentilTitulo() ? 0
                : relativa < props.getPercentilAlto() ? 1
                : relativa < props.getPercentilMedio() ? 2 : 3;
        AlvoMeta[] opcoes = mataMata
                ? new AlvoMeta[]{AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.QUARTAS, AlvoMeta.PRIMEIRA_FASE}
                : new AlvoMeta[]{AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA, AlvoMeta.EVITAR_ZONA_BAIXA};
        return opcoes[faixa];
    }

    /** Em copas com entrada em fase avancada, a meta nao pode ser algo que o clube ja tem garantido. */
    private AlvoMeta ajustarPelaEntrada(AlvoMeta alvo, Integer profundidadeEntrada) {
        if (profundidadeEntrada == null) {
            return alvo;
        }
        int exigida = switch (alvo) {
            case SEMIFINAL -> 1;
            case QUARTAS -> 2;
            default -> -1;
        };
        boolean garantida = exigida >= profundidadeEntrada && exigida >= 0;
        if (garantida || alvo == AlvoMeta.PRIMEIRA_FASE) {
            return profundidadeEntrada == 0 ? AlvoMeta.TITULO : AlvoMeta.PRIMEIRA_FASE;
        }
        return alvo;
    }

    /** Distancia (em fases) entre a fase em que o clube entra e a final; null se o campeonato nao tem fases. */
    private Integer profundidadeDeEntrada(EdicaoCampeonatoEntity edicao, ClubeEntity clube) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        if (fases.isEmpty()) {
            return null;
        }
        int indice = 0;
        for (var pf : participanteFaseRepository.findByEdicao(edicao)) {
            if (pf.getClube().getId().equals(clube.getId())) {
                for (int i = 0; i < fases.size(); i++) {
                    if (fases.get(i).getOrdem() == pf.getOrdemEntrada()) {
                        indice = i;
                    }
                }
                break;
            }
        }
        return fases.size() - 1 - indice;
    }

    private Posicao posicaoDeForca(EdicaoCampeonatoEntity edicao, Long clubeId) {
        Map<Long, Double> forcas = new HashMap<>();
        for (ClubeParticipanteEntity p : participanteRepository.findByEdicao(edicao)) {
            forcas.put(p.getClube().getId(), forcaService.forca(p.getClube()));
        }
        if (!forcas.containsKey(clubeId)) {
            return null;
        }
        List<Long> ordenados = forcas.keySet().stream()
                .sorted(Comparator.<Long, Double>comparing(forcas::get).reversed().thenComparing(Comparator.naturalOrder()))
                .toList();
        return new Posicao(forcas.get(clubeId), ordenados.indexOf(clubeId) + 1, ordenados.size());
    }
}
