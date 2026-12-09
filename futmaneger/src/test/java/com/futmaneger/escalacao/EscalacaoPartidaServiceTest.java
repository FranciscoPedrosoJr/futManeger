package com.futmaneger.escalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.escalacao.DisponibilidadeEscalacaoService;
import com.futmaneger.application.usecase.escalacao.EscalacaoPartidaService;
import com.futmaneger.application.usecase.escalacao.EscalacaoValidator;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class EscalacaoPartidaServiceTest {
    private static final String[] ELENCO_442 = {
            "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
            "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE",
            "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
    };

    private static final String[] ELENCO_433 = {
            "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
            "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO",
            "ATACANTE", "ATACANTE", "ATACANTE",
            "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "ATACANTE", "ATACANTE"
    };
    private static final String[] ELENCO_352 = {
            "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
            "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO",
            "ATACANTE", "ATACANTE",
            "GOLEIRO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"
    };

    private JogadorRepository jogadorRepository;
    private DisponibilidadeEscalacaoService disponibilidadeService;
    private EscalacaoPartidaService service;
    private ClubeEntity clube;

    @BeforeEach
    void configurar() {
        jogadorRepository = mock(JogadorRepository.class);
        disponibilidadeService = new DisponibilidadeEscalacaoService();
        service = new EscalacaoPartidaService(
                jogadorRepository, new EscalacaoValidator(), disponibilidadeService);
        clube = clube(1L, "Clube");
    }

    @Test
    void recusaEscalacaoAutomaticaComElencoInsuficiente() {
        when(jogadorRepository.findByClube(clube))
                .thenReturn(List.of(jogador(1L, "Craque", "ATACANTE", clube)));

        assertThatThrownBy(() -> service.gerarAutomatica(clube))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("automática válida")
                .hasMessageContaining("Nenhuma formação é viável")
                .hasMessageContaining("busque reforços");
    }

    @Test
    void geraEscalacaoAutomaticaComOnzeTitularesESeisReservas() {
        when(jogadorRepository.findByClube(clube)).thenReturn(elenco(clube));

        EscalacaoEntity escalacao = service.gerarAutomatica(clube);

        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .hasSize(11);
        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.RESERVA)
                .hasSize(6);
    }

    @Test
    void usa433QuandoEssaEhAUnicaFormacaoViavel() {
        List<Jogador> jogadores = elenco(clube, ELENCO_433);
        when(jogadorRepository.findByClube(clube)).thenReturn(jogadores);

        var disponibilidade = disponibilidadeService.analisar(jogadores);
        EscalacaoEntity escalacao = service.gerarAutomatica(clube);

        assertThat(disponibilidade.situacao()).isEqualTo("ESCALAVEL");
        assertThat(disponibilidade.formacaoRecomendada()).isEqualTo("4-3-3");
        assertThat(escalacao.getFormacao()).isEqualTo("4-3-3");
        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .hasSize(11);
        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.RESERVA)
                .hasSize(6);
    }

    @Test
    void usa352QuandoElencoNaoConsegueMontar442() {
        List<Jogador> jogadores = elenco(clube, ELENCO_352);
        when(jogadorRepository.findByClube(clube)).thenReturn(jogadores);

        var disponibilidade = disponibilidadeService.analisar(jogadores);
        EscalacaoEntity escalacao = service.gerarAutomatica(clube);

        assertThat(disponibilidade.situacao()).isEqualTo("ESCALAVEL");
        assertThat(disponibilidade.formacaoRecomendada()).isEqualTo("3-5-2");
        assertThat(escalacao.getFormacao()).isEqualTo("3-5-2");
        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .hasSize(11);
        assertThat(escalacao.getJogadores())
                .filteredOn(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.RESERVA)
                .hasSize(6);
    }

    @Test
    void recusaEscalacaoLegadaComApenasUmTitular() {
        EscalacaoEntity legada = new EscalacaoEntity();
        legada.setClube(clube);
        legada.setFormacao("4-4-2");
        adicionar(legada, jogador(1L, "Craque", "ATACANTE", clube),
                EscalacaoJogadorEntity.TipoJogador.TITULAR);

        assertThatThrownBy(() -> service.validar(legada, clube))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("inválida ou desatualizada")
                .hasMessageContaining("exatamente 11 titulares");
    }

    @Test
    void recusaEscalacaoQuandoTitularFoiVendido() {
        when(jogadorRepository.findByClube(clube)).thenReturn(elenco(clube));
        EscalacaoEntity escalacao = service.gerarAutomatica(clube);
        ClubeEntity comprador = clube(2L, "Comprador");
        escalacao.getJogadores().stream()
                .filter(item -> item.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .findFirst().orElseThrow().getJogador().setClube(comprador);

        assertThatThrownBy(() -> service.validar(escalacao, clube))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("não pertencem mais ao clube")
                .hasMessageContaining("Cadastre uma nova escalação");
    }

    private List<Jogador> elenco(ClubeEntity dono) {
        return elenco(dono, ELENCO_442);
    }

    private List<Jogador> elenco(ClubeEntity dono, String[] posicoes) {
        List<Jogador> jogadores = new ArrayList<>();
        for (int i = 0; i < posicoes.length; i++) {
            jogadores.add(jogador((long) i + 1, "J" + i, posicoes[i], dono));
        }
        return jogadores;
    }

    private Jogador jogador(Long id, String nome, String posicao, ClubeEntity dono) {
        Jogador jogador = new Jogador(nome, posicao, 70, false, false, dono);
        ReflectionTestUtils.setField(jogador, "id", id);
        return jogador;
    }

    private ClubeEntity clube(Long id, String nome) {
        ClubeEntity resultado = new ClubeEntity(nome, "SP", "Brasil");
        resultado.setId(id);
        return resultado;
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
