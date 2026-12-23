package com.futmaneger.application.usecase.vinculo;

import com.futmaneger.application.dto.VinculoTecnicoClubeRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.domain.entity.Clube;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.math.BigDecimal;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VincularTecnicoAoClubeUseCase {

    private final ClubeJpaRepository clubeRepository;
    private final TecnicoJpaRepository tecnicoRepository;
    private final ApplicationEventPublisher publisher;

    public VincularTecnicoAoClubeUseCase(ClubeJpaRepository clubeRepository, TecnicoJpaRepository tecnicoRepository,
                                        ApplicationEventPublisher publisher) {
        this.clubeRepository = clubeRepository;
        this.tecnicoRepository = tecnicoRepository;
        this.publisher = publisher;
    }

    @Transactional
    public void vincular(VinculoTecnicoClubeRequestDTO request) {
        ClubeEntity clube = clubeRepository.findById(request.clubeId())
                .orElseThrow(() -> new NaoEncontradoException("Clube não encontrado"));
        TecnicoEntity tecnico = tecnicoRepository.findById(request.tecnicoId())
                .orElseThrow(() -> new NaoEncontradoException("Técnico não encontrado"));

        boolean tecnicoJaVinculado = clubeRepository.existsByTecnico_Id(request.tecnicoId());
        if (tecnicoJaVinculado) {
            throw new DadosInvalidosException("Técnico já está vinculado a um clube");
        }

        clube.setTecnico(tecnico);
        clubeRepository.save(clube);
        publisher.publishEvent(new TecnicoVinculadoEvent(tecnico.getId(), clube.getId()));
    }
}
