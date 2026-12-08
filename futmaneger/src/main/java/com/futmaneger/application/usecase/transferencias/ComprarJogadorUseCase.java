package com.futmaneger.application.usecase.transferencias;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.financeiro.MovimentacaoFinanceiraService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.CategoriaTransacao;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.presentation.response.ComprarJogadorResponse;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ComprarJogadorUseCase {
    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final JogadorRepository jogadorRepository;
    private final MovimentacaoFinanceiraService movimentacaoFinanceira;

    public ComprarJogadorUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            JogadorRepository jogadorRepository,
            MovimentacaoFinanceiraService movimentacaoFinanceira
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.jogadorRepository = jogadorRepository;
        this.movimentacaoFinanceira = movimentacaoFinanceira;
    }

    @Transactional
    public ComprarJogadorResponse executar(Long jogadorId) {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new NaoEncontradoException("Jogador não encontrado"));
        validarCompraDoProprioJogador(clube, jogador);

        BigDecimal preco = jogador.getValorMercado();
        if (preco == null) {
            throw new DadosInvalidosException(
                    "O jogador " + jogador.getNome() + " não possui valor de mercado"
            );
        }

        TransacaoFinanceiraEntity transacao = movimentacaoFinanceira.debitar(
                clube,
                preco,
                CategoriaTransacao.TRANSFERENCIA,
                "Compra do jogador: " + jogador.getNome(),
                jogador.getId()
        );
        jogador.setClube(clube);
        jogadorRepository.save(jogador);

        return new ComprarJogadorResponse(
                transacao.getId(),
                transacao.getClubeId(),
                transacao.getJogadorId(),
                transacao.getDescricao(),
                transacao.getValor(),
                transacao.getData()
        );
    }

    private void validarCompraDoProprioJogador(ClubeEntity clube, Jogador jogador) {
        if (jogador.getClube() != null && clube.getId().equals(jogador.getClube().getId())) {
            throw new DadosInvalidosException("O jogador já pertence ao clube autenticado");
        }
    }
}
