package com.futmaneger.application.dto;

import com.futmaneger.domain.entity.PerfilAcesso;

public record TecnicoBuscaResponseDTO(
        Long id,
        String nome,
        String email,
        PerfilAcesso perfil
) {
}
