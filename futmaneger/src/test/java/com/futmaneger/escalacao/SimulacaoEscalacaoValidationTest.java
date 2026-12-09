package com.futmaneger.escalacao;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.SimulacaoRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.escalacao.EscalacaoPartidaService;
import com.futmaneger.application.usecase.escalacao.EscalacaoValidator;
import com.futmaneger.application.usecase.simulacao.SimulacaoUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SimulacaoEscalacaoValidationTest {

    @Test
    void simulacaoNaoUsaEscalacaoLegadaIncompleta() {
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        EscalacaoRepository escalacaoRepository = mock(EscalacaoRepository.class);
        PartidaRepository partidaRepository = mock(PartidaRepository.class);
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        EscalacaoPartidaService escalacaoPartidaService = new EscalacaoPartidaService(
                jogadorRepository, new EscalacaoValidator());
        SimulacaoUseCase useCase = new SimulacaoUseCase(
                clubeRepository, escalacaoRepository, partidaRepository, escalacaoPartidaService);

        ClubeEntity mandante = clube(1L, "Mandante");
        ClubeEntity visitante = clube(2L, "Visitante");
        EscalacaoEntity legada = new EscalacaoEntity();
        legada.setClube(mandante);
        legada.setFormacao("4-4-2");
        adicionar(legada, jogador(10L, mandante));

        when(clubeRepository.findById(1L)).thenReturn(Optional.of(mandante));
        when(clubeRepository.findById(2L)).thenReturn(Optional.of(visitante));
        when(escalacaoRepository.findById(100L)).thenReturn(Optional.of(legada));

        assertThatThrownBy(() -> useCase.simular(new SimulacaoRequestDTO(1L, 2L, 100L)))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("inválida ou desatualizada")
                .hasMessageContaining("exatamente 11 titulares");

        verify(partidaRepository, never()).save(org.mockito.ArgumentMatchers.any(PartidaEntity.class));
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        return clube;
    }

    private Jogador jogador(Long id, ClubeEntity clube) {
        Jogador jogador = new Jogador("Craque", "ATACANTE", 99, false, false, clube);
        ReflectionTestUtils.setField(jogador, "id", id);
        return jogador;
    }

    private void adicionar(EscalacaoEntity escalacao, Jogador jogador) {
        EscalacaoJogadorEntity item = new EscalacaoJogadorEntity();
        item.setEscalacao(escalacao);
        item.setJogador(jogador);
        item.setTipo(EscalacaoJogadorEntity.TipoJogador.TITULAR);
        escalacao.getJogadores().add(item);
    }
}
