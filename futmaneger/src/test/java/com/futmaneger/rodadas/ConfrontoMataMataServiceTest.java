package com.futmaneger.rodadas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.futmaneger.application.usecase.rodadas.ConfrontoMataMataService;
import com.futmaneger.application.usecase.rodadas.ConfrontoMataMataService.ResultadoConfronto;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class ConfrontoMataMataServiceTest {

    private PartidaMataMataRepository repository;
    private ConfrontoMataMataService service;
    private EdicaoCampeonatoEntity edicao;
    private ClubeEntity a;
    private ClubeEntity b;

    @BeforeEach
    void setUp() {
        repository = mock(PartidaMataMataRepository.class);
        service = new ConfrontoMataMataService(repository);
        edicao = new EdicaoCampeonatoEntity();
        a = new ClubeEntity("A", "SP", "Brasil");
        b = new ClubeEntity("B", "SP", "Brasil");
    }

    private PartidaMataMataEntity partida(long id, ClubeEntity casa, ClubeEntity fora, boolean volta) {
        PartidaMataMataEntity p = new PartidaMataMataEntity();
        p.setId(id);
        p.setEdicao(edicao);
        p.setOrdemFase(1);
        p.setConfronto(1);
        p.setClubeMandante(casa);
        p.setClubeVisitante(fora);
        p.setJogoDeVolta(volta);
        return p;
    }

    private void finalizar(PartidaMataMataEntity p, int golsMandante, int golsVisitante) {
        p.setGolsMandante(golsMandante);
        p.setGolsVisitante(golsVisitante);
        p.setFinalizada(true);
    }

    private void confronto(PartidaMataMataEntity... partidas) {
        when(repository.findByEdicaoAndOrdemFase(any(), eq(1))).thenReturn(List.of(partidas));
    }

    @Test
    void jogoDeIdaEmpatadoNaoTemPenaltis() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        confronto(ida, volta);
        finalizar(ida, 1, 1);

        service.definirPenaltisSeNecessario(ida);

        assertThat(ida.isFoiParaPenaltis()).isFalse();
    }

    @Test
    void voltaComAgregadoDesempatadoNaoTemPenaltis() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        confronto(ida, volta);
        finalizar(ida, 2, 0);
        volta.setGolsMandante(1);
        volta.setGolsVisitante(1);

        service.definirPenaltisSeNecessario(volta);

        assertThat(volta.isFoiParaPenaltis()).isFalse();
    }

    @Test
    void voltaEmpatadaMasAgregadoDesempatadoNaoTemPenaltis() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        confronto(ida, volta);
        finalizar(ida, 0, 1);
        volta.setGolsMandante(0);
        volta.setGolsVisitante(0);

        service.definirPenaltisSeNecessario(volta);

        assertThat(volta.isFoiParaPenaltis()).isFalse();
    }

    @RepeatedTest(10)
    void voltaComAgregadoEmpatadoDecidePorPenaltis() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        confronto(ida, volta);
        finalizar(ida, 2, 0);
        volta.setGolsMandante(2);
        volta.setGolsVisitante(0);

        service.definirPenaltisSeNecessario(volta);
        finalizar(volta, 2, 0);

        assertThat(volta.isFoiParaPenaltis()).isTrue();
        ResultadoConfronto resultado = service.resolver(List.of(ida, volta));
        assertThat(resultado.decididoNosPenaltis()).isTrue();
        ClubeEntity esperado = volta.getGolsPenaltisB() > volta.getGolsPenaltisA() ? a : b;
        assertThat(resultado.vencedor()).isSameAs(esperado);
        assertThat(resultado.perdedor()).isNotSameAs(esperado);
    }

    @Test
    void usaOPlacarDeSorteioInformadoSoQuandoHaDisputa() {
        PartidaMataMataEntity unico = partida(1, a, b, false);
        confronto(unico);
        finalizar(unico, 1, 1);
        service.definirPenaltisSeNecessario(unico, () -> new int[]{5, 4});
        assertThat(unico.isFoiParaPenaltis()).isTrue();
        assertThat(unico.getGolsPenaltisA()).isEqualTo(5);
        assertThat(unico.getGolsPenaltisB()).isEqualTo(4);

        PartidaMataMataEntity semEmpate = partida(3, a, b, false);
        confronto(semEmpate);
        finalizar(semEmpate, 2, 0);
        service.definirPenaltisSeNecessario(semEmpate, () -> { throw new AssertionError("nao deveria sortear"); });
        assertThat(semEmpate.isFoiParaPenaltis()).isFalse();
    }

    @Test
    void rejeitaSorteioDePenaltisEmpatado() {
        PartidaMataMataEntity unico = partida(1, a, b, false);
        confronto(unico);
        finalizar(unico, 1, 1);
        assertThatThrownBy(() -> service.definirPenaltisSeNecessario(unico, () -> new int[]{4, 4}))
                .isInstanceOf(IllegalStateException.class);
    }

    @RepeatedTest(10)
    void jogoUnicoEmpatadoDecidePorPenaltis() {
        PartidaMataMataEntity unico = partida(1, a, b, false);
        confronto(unico);
        finalizar(unico, 1, 1);

        service.definirPenaltisSeNecessario(unico);

        assertThat(unico.isFoiParaPenaltis()).isTrue();
        ResultadoConfronto resultado = service.resolver(List.of(unico));
        ClubeEntity esperado = unico.getGolsPenaltisA() > unico.getGolsPenaltisB() ? a : b;
        assertThat(resultado.vencedor()).isSameAs(esperado);
    }

    @Test
    void resolvePeloAgregadoSomandoOsDoisJogos() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        finalizar(ida, 3, 0);
        finalizar(volta, 1, 0);

        ResultadoConfronto resultado = service.resolver(List.of(ida, volta));

        assertThat(resultado.vencedor()).isSameAs(a);
        assertThat(resultado.perdedor()).isSameAs(b);
        assertThat(resultado.golsVencedor()).isEqualTo(3);
        assertThat(resultado.golsPerdedor()).isEqualTo(1);
        assertThat(resultado.decididoNosPenaltis()).isFalse();
    }

    @Test
    void agregadoEmpatadoSemPenaltisNaoSorteiaVencedor() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        finalizar(ida, 1, 0);
        finalizar(volta, 1, 0);

        assertThatThrownBy(() -> service.resolver(List.of(ida, volta)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void naoSimulaVoltaAntesDaIda() {
        PartidaMataMataEntity ida = partida(1, a, b, false);
        PartidaMataMataEntity volta = partida(2, b, a, true);
        confronto(ida, volta);
        volta.setGolsMandante(1);
        volta.setGolsVisitante(1);

        assertThatThrownBy(() -> service.definirPenaltisSeNecessario(volta))
                .isInstanceOf(IllegalStateException.class);
    }
}
