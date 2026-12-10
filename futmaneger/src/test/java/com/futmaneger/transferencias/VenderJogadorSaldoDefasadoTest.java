package com.futmaneger.transferencias;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.VendaJogadorResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.SaldoInsuficienteException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.transferencias.TransferenciaJogadorService;
import com.futmaneger.application.usecase.transferencias.VenderJogadorUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VenderJogadorSaldoDefasadoTest {

    private ClubeDoUsuarioService clubeDoUsuarioService;
    private ClubeJpaRepository clubeRepository;
    private TransferenciaJogadorService transferenciaService;
    private VenderJogadorUseCase useCase;
    private ClubeEntity vendedor;
    private ClubeEntity melhorCandidato;
    private ClubeEntity segundoCandidato;

    @BeforeEach
    void configurar() {
        clubeDoUsuarioService = mock(ClubeDoUsuarioService.class);
        clubeRepository = mock(ClubeJpaRepository.class);
        transferenciaService = mock(TransferenciaJogadorService.class);
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        useCase = new VenderJogadorUseCase(
                clubeDoUsuarioService, jogadorRepository, clubeRepository, transferenciaService);

        vendedor = clube(1L, "Vendedor");
        melhorCandidato = clube(2L, "Melhor candidato");
        segundoCandidato = clube(3L, "Segundo candidato");

        Jogador jogador = mock(Jogador.class);
        when(jogador.getId()).thenReturn(10L);
        when(jogador.getNome()).thenReturn("Craque");
        when(jogador.getClube()).thenReturn(vendedor);
        when(jogador.getValorMercado()).thenReturn(new BigDecimal("100"));
        when(jogador.getForca()).thenReturn(80);
        when(jogadorRepository.findById(10L)).thenReturn(Optional.of(jogador));
        when(clubeDoUsuarioService.obterClubeObrigatorio()).thenReturn(vendedor);
        when(clubeRepository.findAll()).thenReturn(List.of(vendedor, melhorCandidato, segundoCandidato));
        // maior necessidade = média mais baixa
        when(clubeRepository.calcularMediaForca(2L)).thenReturn(75.0);
        when(clubeRepository.calcularMediaForca(3L)).thenReturn(78.0);
    }

    @Test
    void tentaProximoClubeQuandoOMelhorCandidatoPerdeOSaldo() {
        doThrow(new SaldoInsuficienteException("Saldo insuficiente"))
                .when(transferenciaService).transferir(10L, 2L, 1L);

        VendaJogadorResponseDTO resposta = useCase.executar(10L);

        verify(transferenciaService).transferir(10L, 2L, 1L);
        verify(transferenciaService).transferir(10L, 3L, 1L);
        assertThat(resposta.toString()).contains("Segundo candidato");
    }

    @Test
    void naoTentaOutroClubeQuandoOMelhorCandidatoConclui() {
        useCase.executar(10L);

        verify(transferenciaService).transferir(10L, 2L, 1L);
        verify(transferenciaService, never()).transferir(eq(10L), eq(3L), any());
    }

    @Test
    void falhaQuandoTodosOsCandidatosPerdemOSaldo() {
        doThrow(new SaldoInsuficienteException("Saldo insuficiente"))
                .when(transferenciaService).transferir(eq(10L), any(), any());

        assertThatThrownBy(() -> useCase.executar(10L))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("Nenhum clube");
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        clube.setSaldo(new BigDecimal("1000"));
        return clube;
    }
}