package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.usecase.diretoria.AvaliadorDemissaoService;
import com.futmaneger.application.usecase.diretoria.ConfiancaService;
import com.futmaneger.application.usecase.diretoria.ImpactoConfianca;
import com.futmaneger.application.usecase.diretoria.RegraDemissao;
import com.futmaneger.application.usecase.financeiro.EndividamentoService;
import com.futmaneger.application.usecase.vinculo.DesvincularTecnicoDoClubeUseCase;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

class AvaliadorDemissaoServiceTest {

    private static final PartidaFinalizadaEvent PARTIDA = new PartidaFinalizadaEvent(5L, false, 3L, 1L, 2L, 0, 5);

    private ClubeJpaRepository clubeRepository;
    private ConfiancaService confianca;
    private DesvincularTecnicoDoClubeUseCase desvincular;
    private ApplicationEventPublisher publisher;
    private TemporadaJpaRepository temporadas;
    private ClubeEntity clube;
    private final ImpactoConfianca impacto = new ImpactoConfianca(-10, "GOLEADA_SOFRIDA", "0 a 5", "GOLEADA:N5");

    @BeforeEach
    void preparar() {
        clubeRepository = mock(ClubeJpaRepository.class);
        confianca = mock(ConfiancaService.class);
        desvincular = mock(DesvincularTecnicoDoClubeUseCase.class);
        publisher = mock(ApplicationEventPublisher.class);
        temporadas = mock(TemporadaJpaRepository.class);
        when(temporadas.findFirstByEstadoOrderByAnoDesc(any())).thenReturn(Optional.empty());

        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setId(7L);
        clube = new ClubeEntity();
        ReflectionTestUtils.setField(clube, "id", 1L);
        clube.setNome("Atletico");
        clube.setTecnico(tecnico);
        when(clubeRepository.findById(1L)).thenReturn(Optional.of(clube));
        when(clubeRepository.findById(2L)).thenReturn(Optional.empty());
    }

    private AvaliadorDemissaoService avaliador(RegraDemissao... regras) {
        return new AvaliadorDemissaoService(List.of(regras), clubeRepository,
                mock(EdicaoCampeonatoRepository.class), mock(ClubeParticipanteRepository.class),
                mock(com.futmaneger.application.usecase.diretoria.AvaliadorMetaGeralService.class), temporadas,
                mock(EndividamentoService.class), confianca, desvincular, publisher);
    }

    private void confiancaResultante(int valor) {
        when(confianca.aplicar(any(), any(), any()))
                .thenReturn(new ConfiancaService.Resultado(valor, List.of(impacto)));
    }

    @Test
    void demiteQuandoConfiancaChegaAZero() {
        confiancaResultante(0);
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(true);

        avaliador((c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA);

        ArgumentCaptor<TecnicoDemitidoEvent> captor = ArgumentCaptor.forClass(TecnicoDemitidoEvent.class);
        verify(publisher).publishEvent(captor.capture());
        assertThat(captor.getValue().tecnicoId()).isEqualTo(7L);
        assertThat(captor.getValue().motivo()).isEqualTo("GOLEADA_SOFRIDA");
        assertThat(captor.getValue().divida()).isNull();
    }

    @Test
    void naoDemiteEnquantoConfiancaForPositiva() {
        confiancaResultante(12);

        avaliador((c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA);

        verify(desvincular, never()).desvincularSeVinculado(any(), any());
        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void naoPublicaSegundoEventoSeTecnicoJaSaiu() {
        confiancaResultante(0);
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(false);

        avaliador((c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA);

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void semImpactosNaoMexeNaConfianca() {
        avaliador((c, ctx) -> List.of()).aoFinalizarPartida(PARTIDA);

        verify(confianca, never()).aplicar(any(), any(), any());
    }

    @Test
    void registraJogoParaClubeComTecnico() {
        avaliador((c, ctx) -> List.of()).aoFinalizarPartida(PARTIDA);

        verify(confianca).registrarJogo(7L, 1L);
    }

    @Test
    void falhaEmUmaRegraNaoImpedeAsDemais() {
        confiancaResultante(0);
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(true);
        RegraDemissao quebrada = (c, ctx) -> {
            throw new IllegalStateException("erro");
        };

        avaliador(quebrada, (c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA);

        verify(publisher).publishEvent(any(TecnicoDemitidoEvent.class));
    }

    @Test
    void falhaAoAplicarConfiancaNaoPropagaParaQuemPublicouOEvento() {
        when(confianca.aplicar(any(), any(), any())).thenThrow(new IllegalStateException("erro"));

        org.assertj.core.api.Assertions.assertThatCode(
                () -> avaliador((c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA)).doesNotThrowAnyException();

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void falhaAoRegistrarJogoNaoPropagaParaQuemPublicouOEvento() {
        org.mockito.Mockito.doThrow(new IllegalStateException("erro")).when(confianca).registrarJogo(7L, 1L);

        org.assertj.core.api.Assertions.assertThatCode(
                () -> avaliador((c, ctx) -> List.of(impacto)).aoFinalizarPartida(PARTIDA)).doesNotThrowAnyException();
    }
}