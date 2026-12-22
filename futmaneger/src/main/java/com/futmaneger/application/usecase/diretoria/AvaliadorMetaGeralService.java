package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.MetaGeralAvaliadaEvent;
import com.futmaneger.application.evento.TemporadaFinalizadaEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaGeralEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TipoMetaGeral;
import com.futmaneger.infrastructure.persistence.jpa.MetaGeralRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Avalia a meta geral quando a temporada termina. */
@Service
public class AvaliadorMetaGeralService {

    private final MetaGeralRepository metaRepository;
    private final TransacaoFinanceiraRepository transacaoRepository;
    private final ForcaClubeService forcaService;
    private final DiretoriaProperties props;
    private final ApplicationEventPublisher publisher;

    public AvaliadorMetaGeralService(MetaGeralRepository metaRepository,
                                     TransacaoFinanceiraRepository transacaoRepository,
                                     ForcaClubeService forcaService, DiretoriaProperties props,
                                     ApplicationEventPublisher publisher) {
        this.metaRepository = metaRepository;
        this.transacaoRepository = transacaoRepository;
        this.forcaService = forcaService;
        this.props = props;
        this.publisher = publisher;
    }

    @Transactional(readOnly = true)
    public List<Long> clubesComMetaAberta(Long temporadaId) {
        return metaRepository.findByTemporadaIdAndStatus(temporadaId, StatusMeta.EM_ANDAMENTO).stream()
                .map(MetaGeralEntity::getClubeId).distinct().toList();
    }

    @Transactional
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, TemporadaFinalizadaEvent evento) {
        Long tecnicoId = clube.getTecnico().getId();
        Optional<MetaGeralEntity> encontrada = metaRepository
                .findByTecnicoIdAndClubeIdAndTemporadaId(tecnicoId, clube.getId(), evento.temporadaId())
                .filter(m -> m.getStatus() == StatusMeta.EM_ANDAMENTO);
        if (encontrada.isEmpty()) {
            return List.of();
        }
        MetaGeralEntity meta = encontrada.get();
        boolean cumprida = meta.getTipo() == TipoMetaGeral.ELENCO
                ? BigDecimal.valueOf(forcaService.forca(clube)).compareTo(meta.getValorAlvo()) >= 0
                : transacaoRepository.somarReceitas(clube.getId(), evento.temporadaId())
                        .compareTo(meta.getValorAlvo()) > 0;
        meta.setStatus(cumprida ? StatusMeta.CUMPRIDA : StatusMeta.FALHOU);
        meta.setAvaliadaEm(LocalDateTime.now());
        metaRepository.save(meta);
        publisher.publishEvent(new MetaGeralAvaliadaEvent(tecnicoId, clube.getId(), clube.getNome(),
                evento.temporadaId(), meta.getTipo(), cumprida));
        int valor = cumprida ? props.getImpactoMetaGeralCumprida() : props.getImpactoMetaGeralFalhou();
        return List.of(new ImpactoConfianca(valor, cumprida ? "META_GERAL_CUMPRIDA" : "META_GERAL_FALHOU",
                "Meta geral da temporada (" + meta.getTipo().getDescricao() + ")"
                        + (cumprida ? " cumprida" : " não cumprida"),
                "METAGERAL:" + meta.getId()));
    }
}