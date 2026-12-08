package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.financeiro.MovimentacaoFinanceiraService;
import com.futmaneger.application.usecase.transferencias.VenderJogadorUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoTransferenciaRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransferenciaOwnershipTest {
    @Mock
    private ClubeDoUsuarioService clubeDoUsuarioService;

    @Mock
    private JogadorRepository jogadorRepository;

    @Mock
    private ClubeJpaRepository clubeRepository;

    @Mock
    private HistoricoTransferenciaRepository historicoRepository;

    @Mock
    private MovimentacaoFinanceiraService movimentacaoFinanceira;

    private VenderJogadorUseCase useCase;

    @BeforeEach
    void configurar() {
        useCase = new VenderJogadorUseCase(
                clubeDoUsuarioService,
                jogadorRepository,
                clubeRepository,
                historicoRepository,
                movimentacaoFinanceira
        );
    }

    @Test
    void recusaVendaDeJogadorDoAdversario() {
        ClubeEntity clubeAutenticado = clube(1L, "Clube autenticado");
        ClubeEntity adversario = clube(2L, "Adversário");
        Jogador jogador = mock(Jogador.class);
        when(jogador.getClube()).thenReturn(adversario);
        when(jogadorRepository.findById(20L)).thenReturn(Optional.of(jogador));
        when(clubeDoUsuarioService.obterClubeObrigatorio()).thenReturn(clubeAutenticado);

        assertThatThrownBy(() -> useCase.executar(20L))
                .isInstanceOf(AcessoNegadoException.class)
                .hasMessageContaining("clube autenticado");

        verifyNoInteractions(clubeRepository, historicoRepository, movimentacaoFinanceira);
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        return clube;
    }
}
