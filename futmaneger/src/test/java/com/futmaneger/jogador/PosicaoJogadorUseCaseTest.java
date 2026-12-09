package com.futmaneger.jogador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.AtualizarJogadorRequestDTO;
import com.futmaneger.application.dto.JogadorLoteRequestDTO;
import com.futmaneger.application.dto.JogadorRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.jogador.AtualizarJogadorUseCase;
import com.futmaneger.application.usecase.jogador.CadastrarJogadoresUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PosicaoJogadorUseCaseTest {

    @Test
    void cadastroNormalizaPosicaoCanonica() {
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        ClubeEntity clube = clube();
        when(clubeRepository.findById(1L)).thenReturn(Optional.of(clube));
        CadastrarJogadoresUseCase useCase = new CadastrarJogadoresUseCase(
                jogadorRepository, clubeRepository);

        useCase.cadastrarLote(new JogadorLoteRequestDTO(List.of(
                new JogadorRequestDTO("Goleiro", "  goleiro  ", 70, false, false, 1L))));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Jogador>> captor = ArgumentCaptor.forClass(List.class);
        verify(jogadorRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).singleElement()
                .extracting(Jogador::getPosicao)
                .isEqualTo("GOLEIRO");
    }

    @Test
    void cadastroRecusaPosicaoForaDoVocabulario() {
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        when(clubeRepository.findById(1L)).thenReturn(Optional.of(clube()));
        CadastrarJogadoresUseCase useCase = new CadastrarJogadoresUseCase(
                jogadorRepository, clubeRepository);

        assertThatThrownBy(() -> useCase.cadastrarLote(new JogadorLoteRequestDTO(List.of(
                new JogadorRequestDTO("Volante", "VOLANTE", 70, false, false, 1L)))))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("Posição inválida")
                .hasMessageContaining("MEIO_CAMPO");
        verify(jogadorRepository, never()).saveAll(any());
    }

    @Test
    void edicaoNormalizaPosicaoERecusaValorDesconhecido() {
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        JogadorJpaRepository jogadorJpaRepository = mock(JogadorJpaRepository.class);
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        Jogador jogador = new Jogador("Jogador", "ATACANTE", 70, false, false, clube());
        when(jogadorRepository.findById(10L)).thenReturn(Optional.of(jogador));
        when(jogadorJpaRepository.save(jogador)).thenReturn(jogador);
        AtualizarJogadorUseCase useCase = new AtualizarJogadorUseCase(
                jogadorRepository, jogadorJpaRepository, clubeRepository);

        useCase.atualizar(10L, new AtualizarJogadorRequestDTO(
                null, " meio_campo ", null, null, null, null, null));
        assertThat(jogador.getPosicao()).isEqualTo("MEIO_CAMPO");

        assertThatThrownBy(() -> useCase.atualizar(10L, new AtualizarJogadorRequestDTO(
                null, "VOLANTE", null, null, null, null, null)))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("Posição inválida");
        verify(jogadorJpaRepository).save(jogador);
    }

    private ClubeEntity clube() {
        ClubeEntity clube = new ClubeEntity("Clube", "SP", "Brasil");
        clube.setId(1L);
        return clube;
    }
}
