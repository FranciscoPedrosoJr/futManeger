package com.futmaneger.application.usecase.tecnico;

import com.futmaneger.application.dto.TecnicoBuscaResponseDTO;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BuscarTecnicoUseCase {
    private final TecnicoJpaRepository tecnicoJpaRepository;

    public BuscarTecnicoUseCase(TecnicoJpaRepository tecnicoJpaRepository) {
        this.tecnicoJpaRepository = tecnicoJpaRepository;
    }

    @Transactional(readOnly = true)
    public List<TecnicoBuscaResponseDTO> buscarTodos() {
        return tecnicoJpaRepository.findAll().stream()
                .map(tecnico -> new TecnicoBuscaResponseDTO(
                        tecnico.getId(),
                        tecnico.getNome(),
                        tecnico.getEmail(),
                        tecnico.getPerfil()
                ))
                .toList();
    }
}
