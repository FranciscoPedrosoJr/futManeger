package com.futmaneger.rodadas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.usecase.financeiro.PremiacaoService;
import com.futmaneger.application.usecase.rodadas.ConfrontoMataMataService;
import com.futmaneger.application.usecase.rodadas.GerarMataMataConfiguravelUseCase;
import com.futmaneger.application.usecase.simulacao.SimularRodadaUseCase;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity.FaseMataMata;
import com.futmaneger.infrastructure.persistence.entity.RodadaEntity;
import com.futmaneger.infrastructure.persistence.entity.TabelaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import com.futmaneger.infrastructure.persistence.jpa.RodadaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CampeaoMataMataLegadoTest {

    private static final long EDICAO_ID = 1L;
    private static final long RODADA_ID = 10L;

    private PartidaMataMataRepository partidaMataMataRepository;
    private TabelaCampeonatoRepository tabelaRepository;
    private EdicaoCampeonatoRepository edicaoRepository;
    private PremiacaoService premiacaoService;
    private SimularRodadaUseCase simularRodada;

    private EdicaoCampeonatoEntity edicao;
    private RodadaEntity rodadaDaFinal;
    private ClubeEntity lider;
    private ClubeEntity adversario;

    @BeforeEach
    void prepararEdicaoNaFinal() {
        partidaMataMataRepository = mock(PartidaMataMataRepository.class);
        tabelaRepository = mock(TabelaCampeonatoRepository.class);
        edicaoRepository = mock(EdicaoCampeonatoRepository.class);
        premiacaoService = mock(PremiacaoService.class);
        RodadaRepository rodadaRepository = mock(RodadaRepository.class);
        GerarMataMataConfiguravelUseCase configuravel = mock(GerarMataMataConfiguravelUseCase.class);

        simularRodada = new SimularRodadaUseCase(
                rodadaRepository, mock(PartidaRepository.class), null, null, tabelaRepository, edicaoRepository, null, null, null,
                partidaMataMataRepository, null, configuravel,
                new ConfrontoMataMataService(partidaMataMataRepository),
                premiacaoService, null, null, null, null, null,
                mock(com.futmaneger.application.usecase.diretoria.DiretoriaEventosPublisher.class));

        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        edicao = new EdicaoCampeonatoEntity();
        edicao.setId(EDICAO_ID);
        edicao.setCampeonato(campeonato);
        edicao.setMataMataIniciado(true);
        edicao.setFaseAtualMataMata(FaseMataMata.FINAL);

        rodadaDaFinal = new RodadaEntity();
        rodadaDaFinal.setNumero(0);

        lider = clube(1L, "Lider");
        adversario = clube(2L, "Adversario");

        when(edicaoRepository.findById(EDICAO_ID)).thenReturn(Optional.of(edicao));
        when(configuravel.possuiFasesConfiguradas(campeonato)).thenReturn(false);
        when(rodadaRepository.findByIdAndEdicaoIdWithFetch(RODADA_ID, EDICAO_ID))
                .thenReturn(Optional.of(rodadaDaFinal));
    }

    @Test
    void defineVencedorDaFinalComoCampeaoQuandoLiderDaTabelaPerde() {
        PartidaMataMataEntity finalDoCampeonato = finalFinalizada(lider, adversario, 0, 2);
        informarFinal(finalDoCampeonato);
        informarLiderDaTabela(lider);

        simularRodada.executar(EDICAO_ID, RODADA_ID);

        assertThat(edicao.getCampeao()).isSameAs(adversario);
        assertThat(edicao.getVice()).isSameAs(lider);
        assertThat(edicao.getEmAndamento()).isFalse();
        verify(premiacaoService).premiar(edicao.getCampeonato(), adversario, lider);
    }

    @Test
    void defineMandanteComoCampeaoQuandoVenceAFinal() {
        informarFinal(finalFinalizada(lider, adversario, 3, 1));

        simularRodada.executar(EDICAO_ID, RODADA_ID);

        assertThat(edicao.getCampeao()).isSameAs(lider);
        assertThat(edicao.getVice()).isSameAs(adversario);
        verify(premiacaoService).premiar(edicao.getCampeonato(), lider, adversario);
    }

    private void informarFinal(PartidaMataMataEntity partidaFinal) {
        when(partidaMataMataRepository.findByRodada(rodadaDaFinal)).thenReturn(List.of(partidaFinal));
        when(partidaMataMataRepository.findByEdicaoAndFase(eq(edicao), eq(FaseMataMata.FINAL)))
                .thenReturn(List.of(partidaFinal));
    }

    private void informarLiderDaTabela(ClubeEntity clube) {
        TabelaCampeonatoEntity primeiro = new TabelaCampeonatoEntity();
        primeiro.setClube(clube);
        when(tabelaRepository.findByEdicaoOrderByPontosDescSaldoGolsDescGolsProDesc(edicao))
                .thenReturn(List.of(primeiro));
    }

    private PartidaMataMataEntity finalFinalizada(ClubeEntity mandante, ClubeEntity visitante,
                                                  int golsMandante, int golsVisitante) {
        PartidaMataMataEntity partida = new PartidaMataMataEntity();
        partida.setEdicao(edicao);
        partida.setFase(FaseMataMata.FINAL);
        partida.setClubeMandante(mandante);
        partida.setClubeVisitante(visitante);
        partida.setGolsMandante(golsMandante);
        partida.setGolsVisitante(golsVisitante);
        partida.setFinalizada(true);
        return partida;
    }

    private ClubeEntity clube(long id, String nome) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setId(id);
        return clube;
    }
}
