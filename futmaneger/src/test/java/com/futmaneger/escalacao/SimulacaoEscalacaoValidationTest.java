package com.futmaneger.escalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.SimulacaoRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.escalacao.DisponibilidadeEscalacaoService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class SimulacaoEscalacaoValidationTest {

    @Test
    void simulacaoNaoUsaEscalacaoLegadaIncompleta() {
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        EscalacaoRepository escalacaoRepository = mock(EscalacaoRepository.class);
        PartidaRepository partidaRepository = mock(PartidaRepository.class);
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        EscalacaoPartidaService escalacaoPartidaService = new EscalacaoPartidaService(
                jogadorRepository, new EscalacaoValidator(),
                new DisponibilidadeEscalacaoService());
        SimulacaoUseCase useCase = new SimulacaoUseCase(
                clubeRepository, escalacaoRepository, partidaRepository, escalacaoPartidaService,
                new com.futmaneger.application.usecase.simulacao.MotorPartidaService(
                        new com.futmaneger.infrastructure.config.MotorPartidaProperties()));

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

    @Test
    void simulacaoGeraVisitanteAutomaticoEm352QuandoNecessario() {
        ClubeJpaRepository clubeRepository = mock(ClubeJpaRepository.class);
        EscalacaoRepository escalacaoRepository = mock(EscalacaoRepository.class);
        PartidaRepository partidaRepository = mock(PartidaRepository.class);
        JogadorRepository jogadorRepository = mock(JogadorRepository.class);
        EscalacaoPartidaService escalacaoPartidaService = new EscalacaoPartidaService(
                jogadorRepository, new EscalacaoValidator(),
                new DisponibilidadeEscalacaoService());
        SimulacaoUseCase useCase = new SimulacaoUseCase(
                clubeRepository, escalacaoRepository, partidaRepository, escalacaoPartidaService,
                new com.futmaneger.application.usecase.simulacao.MotorPartidaService(
                        new com.futmaneger.infrastructure.config.MotorPartidaProperties()));

        ClubeEntity mandante = clube(1L, "Mandante");
        ClubeEntity visitante = clube(2L, "Visitante");
        String[] posicoes442 = {
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE",
                "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
        };
        String[] posicoes352 = {
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO",
                "ATACANTE", "ATACANTE",
                "GOLEIRO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"
        };
        EscalacaoEntity escalacaoMandante = escalacao(
                mandante, "4-4-2", posicoes442, 1L);

        when(clubeRepository.findById(1L)).thenReturn(Optional.of(mandante));
        when(clubeRepository.findById(2L)).thenReturn(Optional.of(visitante));
        when(escalacaoRepository.findById(100L)).thenReturn(Optional.of(escalacaoMandante));
        when(jogadorRepository.findByClube(visitante))
                .thenReturn(jogadores(visitante, posicoes352, 100L));
        when(escalacaoRepository.save(any(EscalacaoEntity.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        useCase.simular(new SimulacaoRequestDTO(1L, 2L, 100L));

        ArgumentCaptor<EscalacaoEntity> captor = ArgumentCaptor.forClass(EscalacaoEntity.class);
        verify(escalacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getFormacao()).isEqualTo("3-5-2");
        assertThat(captor.getValue().getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .hasSize(11);
        verify(partidaRepository).save(any(PartidaEntity.class));
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        return clube;
    }

    private EscalacaoEntity escalacao(
            ClubeEntity clube,
            String formacao,
            String[] posicoes,
            long primeiroId
    ) {
        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setFormacao(formacao);
        List<Jogador> jogadores = jogadores(clube, posicoes, primeiroId);
        for (int i = 0; i < jogadores.size(); i++) {
            adicionar(escalacao, jogadores.get(i), i < 11
                    ? EscalacaoJogadorEntity.TipoJogador.TITULAR
                    : EscalacaoJogadorEntity.TipoJogador.RESERVA);
        }
        return escalacao;
    }

    private List<Jogador> jogadores(
            ClubeEntity clube,
            String[] posicoes,
            long primeiroId
    ) {
        List<Jogador> jogadores = new ArrayList<>();
        for (int i = 0; i < posicoes.length; i++) {
            jogadores.add(jogador(primeiroId + i, posicoes[i], clube));
        }
        return jogadores;
    }

    private Jogador jogador(Long id, ClubeEntity clube) {
        return jogador(id, "ATACANTE", clube);
    }

    private Jogador jogador(Long id, String posicao, ClubeEntity clube) {
        Jogador jogador = new Jogador("J" + id, posicao, 70, false, false, clube);
        ReflectionTestUtils.setField(jogador, "id", id);
        return jogador;
    }

    private void adicionar(EscalacaoEntity escalacao, Jogador jogador) {
        adicionar(escalacao, jogador, EscalacaoJogadorEntity.TipoJogador.TITULAR);
    }

    private void adicionar(
            EscalacaoEntity escalacao,
            Jogador jogador,
            EscalacaoJogadorEntity.TipoJogador tipo
    ) {
        EscalacaoJogadorEntity item = new EscalacaoJogadorEntity();
        item.setEscalacao(escalacao);
        item.setJogador(jogador);
        item.setTipo(tipo);
        escalacao.getJogadores().add(item);
    }
}
