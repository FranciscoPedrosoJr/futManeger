package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.usecase.financeiro.ReceitaInstitucionalService;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaGeralEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMetaGeral;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaGeralRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Meta geral da temporada, escolhida pelo estado do clube: elenco abaixo da mediana dos clubes da
 * temporada recebe meta de elenco; os demais recebem meta de arrecadacao.
 */
@Service
public class GeradorMetaGeralService {

    private final MetaGeralRepository metaRepository;
    private final TemporadaJpaRepository temporadaRepository;
    private final ClubeParticipanteRepository participanteRepository;
    private final TransacaoFinanceiraRepository transacaoRepository;
    private final JogadorRepository jogadorRepository;
    private final ReceitaInstitucionalService receitaService;
    private final ForcaClubeService forcaService;
    private final DiretoriaProperties props;

    public GeradorMetaGeralService(MetaGeralRepository metaRepository, TemporadaJpaRepository temporadaRepository,
                                   ClubeParticipanteRepository participanteRepository,
                                   TransacaoFinanceiraRepository transacaoRepository,
                                   JogadorRepository jogadorRepository, ReceitaInstitucionalService receitaService,
                                   ForcaClubeService forcaService, DiretoriaProperties props) {
        this.metaRepository = metaRepository;
        this.temporadaRepository = temporadaRepository;
        this.participanteRepository = participanteRepository;
        this.transacaoRepository = transacaoRepository;
        this.jogadorRepository = jogadorRepository;
        this.receitaService = receitaService;
        this.forcaService = forcaService;
        this.props = props;
    }

    /** Cria a meta geral se ainda nao existir. Devolve a linha de descricao para a mensagem de metas. */
    @Transactional
    public Optional<String> gerar(ClubeEntity clube, TemporadaEntity temporada) {
        Long tecnicoId = clube.getTecnico().getId();
        if (metaRepository.existsByTecnicoIdAndClubeIdAndTemporadaId(tecnicoId, clube.getId(), temporada.getId())) {
            return Optional.empty();
        }
        double forca = forcaService.forca(clube);
        MetaGeralEntity meta = new MetaGeralEntity();
        meta.setTecnicoId(tecnicoId);
        meta.setClubeId(clube.getId());
        meta.setTemporadaId(temporada.getId());
        String linha;
        if (forca < medianaDaTemporada(temporada, clube, forca)) {
            BigDecimal base = decimal(forca);
            BigDecimal alvo = decimal(forca + props.getEvolucaoElenco());
            meta.setTipo(TipoMetaGeral.ELENCO);
            meta.setValorBase(base);
            meta.setValorAlvo(alvo);
            linha = "Meta geral: " + TipoMetaGeral.ELENCO.getDescricao() + ", de " + base + " para " + alvo;
        } else {
            BigDecimal alvo = referenciaDeArrecadacao(clube, temporada);
            meta.setTipo(TipoMetaGeral.ARRECADACAO);
            meta.setValorBase(alvo);
            meta.setValorAlvo(alvo);
            linha = "Meta geral: superar a arrecadação de "
                    + NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(alvo) + " na temporada";
        }
        metaRepository.save(meta);
        return Optional.of(linha);
    }

    @Transactional
    public void cancelarAbertas(Long tecnicoId, Long clubeIdPreservado) {
        for (MetaGeralEntity meta : metaRepository.findByTecnicoIdAndStatus(tecnicoId, StatusMeta.EM_ANDAMENTO)) {
            if (!meta.getClubeId().equals(clubeIdPreservado)) {
                meta.setStatus(StatusMeta.CANCELADA);
                meta.setAvaliadaEm(LocalDateTime.now());
                metaRepository.save(meta);
            }
        }
    }

    private BigDecimal referenciaDeArrecadacao(ClubeEntity clube, TemporadaEntity temporada) {
        BigDecimal anterior = temporadaRepository.findFirstByAnoLessThanOrderByAnoDesc(temporada.getAno())
                .map(t -> transacaoRepository.somarReceitas(clube.getId(), t.getId()))
                .orElse(BigDecimal.ZERO);
        if (anterior.signum() > 0) {
            return anterior.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal valorElenco = receitaService.valorElenco(jogadorRepository.findByClube(clube));
        return valorElenco.multiply(BigDecimal.valueOf(props.getFatorArrecadacaoBase()))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private double medianaDaTemporada(TemporadaEntity temporada, ClubeEntity clube, double forcaDoClube) {
        Map<Long, Double> forcas = new HashMap<>();
        for (EdicaoCampeonatoEntity edicao : temporada.getEdicoes()) {
            for (ClubeParticipanteEntity p : participanteRepository.findByEdicao(edicao)) {
                forcas.computeIfAbsent(p.getClube().getId(), id -> forcaService.forca(p.getClube()));
            }
        }
        forcas.put(clube.getId(), forcaDoClube);
        List<Double> ordenadas = forcas.values().stream().sorted().toList();
        int n = ordenadas.size();
        return n % 2 == 1 ? ordenadas.get(n / 2) : (ordenadas.get(n / 2 - 1) + ordenadas.get(n / 2)) / 2.0;
    }

    private BigDecimal decimal(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP);
    }
}