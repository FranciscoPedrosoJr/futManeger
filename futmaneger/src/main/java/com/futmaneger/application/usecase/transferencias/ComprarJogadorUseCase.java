package com.futmaneger.application.usecase.transferencias;

import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.transferencias.TransferenciaJogadorService.ResultadoTransferencia;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.presentation.response.ComprarJogadorResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComprarJogadorUseCase {

    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final TransferenciaJogadorService transferenciaService;

    public ComprarJogadorUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            TransferenciaJogadorService transferenciaService
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.transferenciaService = transferenciaService;
    }

    @Transactional
    public ComprarJogadorResponse executar(Long jogadorId) {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        if (jogadorId == null) {
            throw new NaoEncontradoException("Jogador não encontrado");
        }

        ResultadoTransferencia resultado = transferenciaService.transferir(jogadorId, clube.getId(), null);
        TransacaoFinanceiraEntity transacao = resultado.transacaoComprador();

        return new ComprarJogadorResponse(
                transacao.getId(),
                transacao.getClubeId(),
                transacao.getJogadorId(),
                transacao.getDescricao(),
                transacao.getValor(),
                transacao.getData()
        );
    }
}