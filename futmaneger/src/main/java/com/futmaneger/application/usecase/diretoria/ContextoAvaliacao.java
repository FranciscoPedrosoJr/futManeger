package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;

public record ContextoAvaliacao(Long edicaoId, int rodadaNumero, Long temporadaId, Endividamento endividamento) {
}