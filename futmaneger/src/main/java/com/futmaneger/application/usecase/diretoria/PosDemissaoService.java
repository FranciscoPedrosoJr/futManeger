package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.infrastructure.persistence.entity.DemissaoTecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.DemissaoTecnicoRepository;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Guarda as demissoes: o veto do clube na temporada e a pendencia de escolher novo clube. */
@Service
public class PosDemissaoService {

    private final DemissaoTecnicoRepository repository;

    public PosDemissaoService(DemissaoTecnicoRepository repository) {
        this.repository = repository;
    }

    @EventListener
    @Transactional
    public void aoDemitir(TecnicoDemitidoEvent evento) {
        DemissaoTecnicoEntity d = new DemissaoTecnicoEntity();
        d.setTecnicoId(evento.tecnicoId());
        d.setClubeId(evento.clubeId());
        d.setClubeNome(evento.clubeNome());
        d.setTemporadaId(evento.temporadaId());
        repository.save(d);
    }

    /** Qualquer novo vinculo resolve as demissoes pendentes do tecnico. */
    @EventListener
    @Transactional
    public void aoVincular(TecnicoVinculadoEvent evento) {
        repository.findByTecnicoIdAndPendenteTrue(evento.tecnicoId()).forEach(d -> {
            d.setPendente(false);
            repository.save(d);
        });
    }

    @Transactional(readOnly = true)
    public Optional<DemissaoTecnicoEntity> pendente(Long tecnicoId) {
        return repository.findFirstByTecnicoIdAndPendenteTrueOrderByIdDesc(tecnicoId);
    }

    /** Clubes que demitiram o tecnico na temporada informada (ou fora de temporada, se ela for null). */
    @Transactional(readOnly = true)
    public Set<Long> clubesVetados(Long tecnicoId, Long temporadaId) {
        return repository.findByTecnicoIdAndTemporadaId(tecnicoId, temporadaId).stream()
                .map(DemissaoTecnicoEntity::getClubeId).collect(Collectors.toSet());
    }
}