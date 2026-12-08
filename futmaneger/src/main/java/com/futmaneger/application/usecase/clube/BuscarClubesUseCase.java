package com.futmaneger.application.usecase.clube;

import com.futmaneger.application.dto.ClubeBuscaResponseDTO;
import com.futmaneger.application.dto.TecnicoBuscaResponseDTO;
import com.futmaneger.application.exception.NenhumClubeCadastradoException;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BuscarClubesUseCase {
    private final ClubeJpaRepository clubeJpaRepository;

    public BuscarClubesUseCase(ClubeJpaRepository clubeJpaRepository) {
        this.clubeJpaRepository = clubeJpaRepository;
    }

    @Transactional(readOnly = true)
    public List<ClubeBuscaResponseDTO> buscarTodos() {
        List<ClubeEntity> clubes = clubeJpaRepository.findAll();
        if (clubes.isEmpty()) {
            throw new NenhumClubeCadastradoException("Nenhum clube cadastrado");
        }
        return clubes.stream()
                .map(this::mapearClube)
                .toList();
    }

    private ClubeBuscaResponseDTO mapearClube(ClubeEntity clube) {
        return new ClubeBuscaResponseDTO(
                clube.getId(),
                clube.getNome(),
                clube.getEstado(),
                clube.getPais(),
                clube.isEhSelecao(),
                clube.getSaldo(),
                clube.getPrecoIngresso(),
                mapearTecnico(clube.getTecnico()),
                clube.getTecnicoId()
        );
    }

    private TecnicoBuscaResponseDTO mapearTecnico(TecnicoEntity tecnico) {
        if (tecnico == null) {
            return null;
        }
        return new TecnicoBuscaResponseDTO(
                tecnico.getId(),
                tecnico.getNome(),
                tecnico.getEmail(),
                tecnico.getPerfil()
        );
    }
}
