package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.application.evento.RodadaConcluidaEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.application.usecase.diretoria.AvaliadorDemissaoService;
import com.futmaneger.application.usecase.diretoria.ContextoAvaliacao;
import com.futmaneger.application.usecase.diretoria.RegraDividaExcessiva;
import com.futmaneger.application.usecase.financeiro.EndividamentoService;
import com.futmaneger.application.usecase.vinculo.DesvincularTecnicoDoClubeUseCase;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

class AvaliadorDemissaoServiceTest {

    private ClubeJpaRepository clubeRepository;
    private EndividamentoService endividamentoService;
    private DesvincularTecnicoDoClubeUseCase desvincular;
    private ApplicationEventPublisher publisher;
    private AvaliadorDemissaoService avaliador;
    private ClubeEntity clube;

    @BeforeEach
    void preparar() {
        clubeRepository = mock(ClubeJpaRepository.class);
        endividamentoService = mock(EndividamentoService.class);
        desvincular = mock(DesvincularTecnicoDoClubeUseCase.class);
        publisher = mock(ApplicationEventPublisher.class);
        TemporadaJpaRepository temporadas = mock(TemporadaJpaRepository.class);
        when(temporadas.findFirstByEstadoOrderByAnoDesc(any())).thenReturn(Optional.empty());
        avaliador = new AvaliadorDemissaoService(List.of(new RegraDividaExcessiva()), clubeRepository,
                temporadas, endividamentoService, desvincular, publisher);

        TecnicoEntity tecnico = new TecnicoEntity();
        ReflectionTestUtils.setField(tecnico, "id", 7L);
        clube = new ClubeEntity();
        ReflectionTestUtils.setField(clube, "id", 1L);
        clube.setNome("Atletico");
        clube.setTecnico(tecnico);
        when(clubeRepository.findById(1L)).thenReturn(Optional.of(clube));
    }

    private Endividamento endividamento(int divida, int limite) {
        BigDecimal d = BigDecimal.valueOf(divida);
        BigDecimal l = BigDecimal.valueOf(limite);
        return new Endividamento(d, l, l.subtract(d), 0, "CRITICO", divida > limite);
    }

    @Test
    void demiteQuandoDividaUltrapassaLimite() {
        when(endividamentoService.calcular(clube)).thenReturn(endividamento(500, 100));
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(true);

        avaliador.aoConcluirRodada(new RodadaConcluidaEvent(3L, 6, Set.of(1L)));

        ArgumentCaptor<TecnicoDemitidoEvent> captor = ArgumentCaptor.forClass(TecnicoDemitidoEvent.class);
        verify(publisher).publishEvent(captor.capture());
        assertThat(captor.getValue().tecnicoId()).isEqualTo(7L);
        assertThat(captor.getValue().divida()).isEqualByComparingTo("500");
        assertThat(captor.getValue().limiteDivida()).isEqualByComparingTo("100");
    }

    @Test
    void naoDemiteDentroDoLimite() {
        when(endividamentoService.calcular(clube)).thenReturn(endividamento(50, 100));

        avaliador.aoConcluirRodada(new RodadaConcluidaEvent(3L, 6, Set.of(1L)));

        verify(desvincular, never()).desvincularSeVinculado(any(), any());
        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void naoPublicaSegundoEventoSeTecnicoJaSaiu() {
        when(endividamentoService.calcular(clube)).thenReturn(endividamento(500, 100));
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(false);

        avaliador.aoConcluirRodada(new RodadaConcluidaEvent(3L, 6, Set.of(1L)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void ignoraClubeSemTecnico() {
        clube.setTecnico(null);

        avaliador.aoConcluirRodada(new RodadaConcluidaEvent(3L, 6, Set.of(1L)));

        verify(endividamentoService, never()).calcular(any(ClubeEntity.class));
    }

    @Test
    void falhaEmUmaRegraNaoImpedeAsDemais() {
        when(endividamentoService.calcular(clube)).thenReturn(endividamento(500, 100));
        when(desvincular.desvincularSeVinculado(1L, 7L)).thenReturn(true);
        com.futmaneger.application.usecase.diretoria.RegraDemissao quebrada = (c, ctx) -> {
            throw new IllegalStateException("erro");
        };
        TemporadaJpaRepository temporadas = mock(TemporadaJpaRepository.class);
        when(temporadas.findFirstByEstadoOrderByAnoDesc(any())).thenReturn(Optional.empty());
        AvaliadorDemissaoService comFalha = new AvaliadorDemissaoService(
                List.of(quebrada, new RegraDividaExcessiva()), clubeRepository, temporadas,
                endividamentoService, desvincular, publisher);

        comFalha.aoConcluirRodada(new RodadaConcluidaEvent(3L, 6, Set.of(1L)));

        verify(publisher).publishEvent(any(TecnicoDemitidoEvent.class));
    }
}