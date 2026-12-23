package com.futmaneger.calendario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.AvancoTemporadaResponseDTO;
import com.futmaneger.application.dto.SituacaoAvanco;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.calendario.AgendamentoCalendarioService;
import com.futmaneger.application.usecase.calendario.AvancarTemporadaUseCase;
import com.futmaneger.application.usecase.calendario.ConsultarCalendarioUseCase;
import com.futmaneger.application.usecase.calendario.ProcessadorEventoCalendarioService;
import com.futmaneger.application.usecase.calendario.ProcessadorEventoCalendarioService.ResultadoProcessamentoEvento;
import com.futmaneger.application.usecase.diretoria.PosDemissaoService;
import com.futmaneger.infrastructure.config.CalendarioProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.DemissaoTecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.EventoCalendarioEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.EventoCalendarioRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AvancarTemporadaDemitidoTest {

    private static final long TEMPORADA_ID = 1L;
    private static final long TECNICO_ID = 7L;

    private ProcessadorEventoCalendarioService processador;
    private ClubeDoUsuarioService clubeDoUsuario;
    private PosDemissaoService posDemissao;
    private AvancarTemporadaUseCase avancar;
    private ClubeEntity clube;
    private EventoCalendarioEntity evento;

    @BeforeEach
    void preparar() {
        TemporadaJpaRepository temporadas = mock(TemporadaJpaRepository.class);
        EventoCalendarioRepository eventos = mock(EventoCalendarioRepository.class);
        AgendamentoCalendarioService agendamento = mock(AgendamentoCalendarioService.class);
        processador = mock(ProcessadorEventoCalendarioService.class);
        ConsultarCalendarioUseCase consulta = mock(ConsultarCalendarioUseCase.class);
        clubeDoUsuario = mock(ClubeDoUsuarioService.class);
        posDemissao = mock(PosDemissaoService.class);
        CalendarioProperties props = new CalendarioProperties();

        TemporadaEntity temporada = new TemporadaEntity();
        ReflectionTestUtils.setField(temporada, "id", TEMPORADA_ID);
        temporada.setEstado(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO);
        temporada.setCalendarioGerado(true);
        when(temporadas.findById(TEMPORADA_ID)).thenReturn(Optional.of(temporada));

        evento = new EventoCalendarioEntity();
        ReflectionTestUtils.setField(evento, "id", 50L);
        ReflectionTestUtils.setField(evento, "data", LocalDate.of(2026, 3, 1));
        when(eventos.findFirstByTemporadaAndStatusInOrderByDataAscOrdemAscIdAsc(any(), any()))
                .thenReturn(Optional.of(evento));

        clube = new ClubeEntity();
        ReflectionTestUtils.setField(clube, "id", 3L);
        clube.setNome("Clube Demitente");
        when(consulta.resumoParaAvanco(eq(TEMPORADA_ID), any()))
                .thenReturn(new ConsultarCalendarioUseCase.ResumoAvanco(LocalDate.of(2026, 3, 1), null, false));
        when(clubeDoUsuario.obterTecnicoIdAutenticado()).thenReturn(Optional.of(TECNICO_ID));

        avancar = new AvancarTemporadaUseCase(temporadas, eventos, agendamento, processador, consulta,
                clubeDoUsuario, posDemissao, props);
    }

    private ResultadoProcessamentoEvento eventoProcessado() {
        return new ResultadoProcessamentoEvento(null, false, false, false, true);
    }

    @Test
    void retornaDemitidoQuandoOTecnicoPerdeOClubeDuranteOAvanco() {
        // Existe clube no inicio; depois do primeiro acontecimento processado o tecnico ja foi demitido.
        when(clubeDoUsuario.obterClubeDoUsuarioAutenticado())
                .thenReturn(Optional.of(clube), Optional.empty());
        when(processador.processarParaAvanco(50L, 3L)).thenReturn(eventoProcessado());
        DemissaoTecnicoEntity demissao = new DemissaoTecnicoEntity();
        demissao.setClubeNome("Clube Demitente");
        when(posDemissao.pendente(TECNICO_ID)).thenReturn(Optional.of(demissao));

        AvancoTemporadaResponseDTO resposta = avancar.executar(TEMPORADA_ID);

        assertThat(resposta.situacao()).isEqualTo(SituacaoAvanco.DEMITIDO);
        assertThat(resposta.mensagem()).contains("Você foi demitido do Clube Demitente")
                .contains("GET /diretoria/clubes-disponiveis").contains("POST /diretoria/clube");
        verify(processador).processarParaAvanco(50L, 3L);
    }

    @Test
    void naoProcessaMaisAcontecimentosDepoisDaDemissao() {
        when(clubeDoUsuario.obterClubeDoUsuarioAutenticado())
                .thenReturn(Optional.of(clube), Optional.empty());
        when(processador.processarParaAvanco(50L, 3L)).thenReturn(eventoProcessado());
        when(posDemissao.pendente(TECNICO_ID)).thenReturn(Optional.empty());

        avancar.executar(TEMPORADA_ID);

        verify(processador, times(1)).processarParaAvanco(any(), any());
        verify(processador, never()).processarPartidaDoUsuario(any(), any());
    }
}
