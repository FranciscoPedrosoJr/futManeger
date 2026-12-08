package com.futmaneger.application.usecase.vinculo;

import com.futmaneger.application.dto.TecnicoClubeResponseDTO;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.domain.repository.ClubeRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BuscarClubeDoTecnicoUseCase {
    private final ClubeRepository clubeRepository;
    private final ClubeDoUsuarioService clubeDoUsuarioService;

    public TecnicoClubeResponseDTO executar(Long tecnicoId) {
        return clubeRepository.buscarPorTecnicoId(tecnicoId)
                .map(this::mapear)
                .orElseGet(this::clubeVazio);
    }

    public TecnicoClubeResponseDTO executarParaUsuario() {
        return clubeDoUsuarioService.obterClubeDoUsuarioAutenticado()
                .map(this::mapear)
                .orElseGet(this::clubeVazio);
    }

    private TecnicoClubeResponseDTO mapear(ClubeEntity clube) {
        return new TecnicoClubeResponseDTO(
                clube.getId(),
                clube.getNome(),
                clube.getEstado(),
                clube.getPais(),
                clube.getSaldo()
        );
    }

    private TecnicoClubeResponseDTO clubeVazio() {
        return new TecnicoClubeResponseDTO(null, null, null, null, null);
    }
}
