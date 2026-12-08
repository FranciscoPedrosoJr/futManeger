package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.EscalacaoRequestDTO;
import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.escalacao.EscalacaoUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoJogadorRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EscalacaoOwnershipTest {
    @Mock
    private ClubeDoUsuarioService clubeDoUsuarioService;

    @Mock
    private JogadorJpaRepository jogadorRepository;

    @Mock
    private EscalacaoRepository escalacaoRepository;

    @Mock
    private EscalacaoJogadorRepository escalacaoJogadorRepository;

    private EscalacaoUseCase useCase;

    @BeforeEach
    void configurar() {
        useCase = new EscalacaoUseCase(
                clubeDoUsuarioService,
                jogadorRepository,
                escalacaoRepository,
                escalacaoJogadorRepository
        );
    }

    @Test
    void recusaJogadorDeClubeAdversario() {
        ClubeEntity clubeAutenticado = clube(1L, "Clube autenticado");
        ClubeEntity adversario = clube(2L, "Adversário");
        Jogador jogadorAdversario = mock(Jogador.class);
        when(jogadorAdversario.getClube()).thenReturn(adversario);
        when(clubeDoUsuarioService.obterClubeObrigatorio()).thenReturn(clubeAutenticado);
        when(jogadorRepository.findAllById(List.of(20L))).thenReturn(List.of(jogadorAdversario));
        EscalacaoRequestDTO request = new EscalacaoRequestDTO(List.of(20L), List.of(), "4-3-3");

        assertThatThrownBy(() -> useCase.escalar(request))
                .isInstanceOf(AcessoNegadoException.class)
                .hasMessageContaining("clube autenticado");

        verify(escalacaoRepository, never()).save(any());
        verifyNoInteractions(escalacaoJogadorRepository);
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        return clube;
    }
}
