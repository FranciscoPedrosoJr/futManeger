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
import com.futmaneger.application.usecase.escalacao.DisponibilidadeEscalacaoService;
import com.futmaneger.application.usecase.escalacao.EscalacaoUseCase;
import com.futmaneger.application.usecase.escalacao.EscalacaoValidator;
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
                escalacaoJogadorRepository,
                new EscalacaoValidator(),
                new DisponibilidadeEscalacaoService()
        );
    }

    @Test
    void recusaJogadorDeClubeAdversario() {
        ClubeEntity clubeAutenticado = clube(1L, "Clube autenticado");
        ClubeEntity adversario = clube(2L, "Adversário");
        when(clubeDoUsuarioService.obterClubeObrigatorio()).thenReturn(clubeAutenticado);
        List<Long> ids = java.util.stream.LongStream.rangeClosed(20, 36).boxed().toList();
        String[] posicoes = {
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE", "ATACANTE",
                "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
        };
        List<Jogador> jogadores = new java.util.ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            Jogador jogador = mock(Jogador.class);
            when(jogador.getId()).thenReturn(ids.get(i));
            org.mockito.Mockito.lenient().when(jogador.getPosicao()).thenReturn(posicoes[i]);
            org.mockito.Mockito.lenient().when(jogador.getClube())
                    .thenReturn(i == 0 ? adversario : clubeAutenticado);
            jogadores.add(jogador);
        }
        when(jogadorRepository.findAllById(ids)).thenReturn(jogadores);
        EscalacaoRequestDTO request = new EscalacaoRequestDTO(ids.subList(0, 11), ids.subList(11, 17), "4-3-3");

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
