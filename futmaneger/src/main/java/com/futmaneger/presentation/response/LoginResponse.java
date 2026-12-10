package com.futmaneger.presentation.response;

import com.futmaneger.domain.entity.PerfilAcesso;

public record LoginResponse(
        Long id,
        String nome,
        String email,
        String token,
        PerfilAcesso perfil
) {
}
