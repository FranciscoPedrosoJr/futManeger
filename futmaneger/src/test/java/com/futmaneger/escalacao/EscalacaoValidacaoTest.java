package com.futmaneger.escalacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.dto.EscalacaoRequestDTO;
import com.futmaneger.application.dto.EscalacaoResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.escalacao.DisponibilidadeEscalacaoService;
import com.futmaneger.application.usecase.escalacao.EscalacaoUseCase;
import com.futmaneger.application.usecase.escalacao.EscalacaoValidator;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoJogadorRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class EscalacaoValidacaoTest {
    private static final String[] TITULARES_442 = {
            "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
            "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"
    };
    private static final String[] RESERVAS = {
            "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
    };

    @Mock
    private ClubeDoUsuarioService clubeDoUsuarioService;
    @Mock
    private JogadorJpaRepository jogadorRepository;
    @Mock
    private EscalacaoRepository escalacaoRepository;
    @Mock
    private EscalacaoJogadorRepository escalacaoJogadorRepository;

    private EscalacaoUseCase useCase;
    private ClubeEntity clube;

    @BeforeEach
    void configurar() {
        useCase = new EscalacaoUseCase(
                clubeDoUsuarioService, jogadorRepository, escalacaoRepository,
                escalacaoJogadorRepository, new EscalacaoValidator(),
                new DisponibilidadeEscalacaoService());
        clube = new ClubeEntity("Clube", "SP", "Brasil");
        clube.setId(1L);
        when(clubeDoUsuarioService.obterClubeObrigatorio()).thenReturn(clube);
    }

    @Test
    void aceitaEscalacaoValidaDe442() {
        List<Jogador> jogadores = elenco(TITULARES_442, RESERVAS);
        stubJogadores(jogadores);
        when(escalacaoRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        EscalacaoResponseDTO resposta = useCase.escalar(request(jogadores, 11, "4-4-2"));

        assertThat(resposta.formacao()).isEqualTo("4-4-2");
        assertThat(resposta.titulares()).hasSize(11);
        assertThat(resposta.reservas()).hasSize(6);
        verify(escalacaoRepository).save(any(EscalacaoEntity.class));
    }

    @Test
    void aceitaFormacoes433e352() {
        List<Jogador> j433 = elenco(Arrays.asList(
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE", "ATACANTE"), RESERVAS);
        stubJogadores(j433);
        when(escalacaoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(useCase.escalar(request(j433, 11, "4-3-3")).formacao()).isEqualTo("4-3-3");

        List<Jogador> j352 = elenco(Arrays.asList(
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"), RESERVAS);
        stubJogadores(j352);
        assertThat(useCase.escalar(request(j352, 11, "3-5-2")).formacao()).isEqualTo("3-5-2");
    }

    @Test
    void recusaUnicoTitular() {
        List<Long> titulares = List.of(1L);
        EscalacaoRequestDTO request = new EscalacaoRequestDTO(titulares, ids(2, 7), "4-4-2");

        assertRecusa(request, "exatamente 11 titulares");
        verify(jogadorRepository, never()).findAllById(any());
    }

    @Test
    void recusaQuantidadeDeReservasDiferenteDeSeis() {
        EscalacaoRequestDTO request = new EscalacaoRequestDTO(ids(1, 11), ids(12, 16), "4-4-2");

        assertRecusa(request, "exatamente 6 reservas");
    }

    @Test
    void recusaFormacaoInvalidaOuNula() {
        assertRecusa(new EscalacaoRequestDTO(ids(1, 11), ids(12, 17), "9-9-9"), "Formação inválida");
        assertRecusa(new EscalacaoRequestDTO(ids(1, 11), ids(12, 17), null), "Formação inválida");
    }

    @Test
    void recusaJogadorRepetidoEntreTitularesEReservas() {
        List<Long> reservas = new ArrayList<>(ids(12, 16));
        reservas.add(1L);

        assertRecusa(new EscalacaoRequestDTO(ids(1, 11), reservas, "4-4-2"), "mais de uma vez");
    }

    @Test
    void recusaEscalacaoSemGoleiro() {
        List<Jogador> jogadores = elenco(Arrays.asList(
                "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"), RESERVAS);
        stubJogadores(jogadores);

        assertRecusa(request(jogadores, 11, "4-4-2"), "goleiro");
    }

    @Test
    void recusaComposicaoQueNaoBateComAFormacao() {
        List<Jogador> jogadores = elenco(TITULARES_442, RESERVAS);
        stubJogadores(jogadores);

        assertRecusa(request(jogadores, 11, "4-3-3"), "exige 3 titular(es) no setor MEIO_CAMPO");
    }

    @Test
    void recusaPosicaoDesconhecida() {
        List<Jogador> jogadores = elenco(Arrays.asList(
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "TECNICO"), RESERVAS);
        stubJogadores(jogadores);

        assertRecusa(request(jogadores, 11, "4-4-2"), "posição não reconhecida");
    }

    @Test
    void disponibilidadeIndicaEscalavelQuandoHaFormacaoViavel() {
        when(jogadorRepository.findByClube(clube)).thenReturn(elenco(TITULARES_442, RESERVAS));

        var resposta = useCase.consultarDisponibilidade();

        assertThat(resposta.situacao()).isEqualTo("ESCALAVEL");
        assertThat(resposta.formacaoRecomendada()).isEqualTo("4-4-2");
        assertThat(resposta.formacoes()).filteredOn(f -> f.formacao().equals("4-4-2"))
                .allMatch(f -> f.viavel());
        assertThat(resposta.formacoes()).filteredOn(f -> f.formacao().equals("4-3-3"))
                .allMatch(f -> f.viavel());
    }

    @Test
    void disponibilidadeIndicaFormacoesInviaveisMasEscalavel() {
        // Só 3 defensores e 2 atacantes: 4-4-2 e 4-3-3 faltam jogadores, 3-5-2 serve.
        List<Jogador> jogadores = elenco(Arrays.asList(
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE"),
                new String[] {"GOLEIRO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO"});
        when(jogadorRepository.findByClube(clube)).thenReturn(jogadores);

        var resposta = useCase.consultarDisponibilidade();

        assertThat(resposta.situacao()).isEqualTo("ESCALAVEL");
        assertThat(resposta.formacaoRecomendada()).isEqualTo("3-5-2");
        var f442 = resposta.formacoes().stream().filter(f -> f.formacao().equals("4-4-2")).findFirst().orElseThrow();
        assertThat(f442.viavel()).isFalse();
        assertThat(f442.faltamDefensores()).isEqualTo(1);
    }

    @Test
    void disponibilidadeIndicaBuscarReforcosQuandoNenhumaFormacaoServe() {
        when(jogadorRepository.findByClube(clube)).thenReturn(
                elenco(Arrays.asList("ATACANTE", "ATACANTE", "ATACANTE"), new String[0]));

        var resposta = useCase.consultarDisponibilidade();

        assertThat(resposta.situacao()).isEqualTo("BUSCAR_REFORCOS");
        assertThat(resposta.totalJogadores()).isEqualTo(3);
        assertThat(resposta.minimoJogadores()).isEqualTo(17);
        assertThat(resposta.formacoes()).noneMatch(f -> f.viavel());
        var f433 = resposta.formacoes().stream().filter(f -> f.formacao().equals("4-3-3")).findFirst().orElseThrow();
        assertThat(f433.faltamGoleiros()).isEqualTo(1);
        assertThat(f433.faltamDefensores()).isEqualTo(4);
        assertThat(f433.faltamAtacantes()).isZero();
        // 17 - (3 existentes + 8 faltantes de setor) = 6 reservas
        assertThat(f433.faltamReservas()).isEqualTo(6);
    }

    @Test
    void disponibilidadeExplicitaPosicoesLegadasDesconhecidas() {
        when(jogadorRepository.findByClube(clube)).thenReturn(
                elenco(Arrays.asList("VOLANTE"), new String[0]));

        var resposta = useCase.consultarDisponibilidade();

        assertThat(resposta.elenco().posicoesDesconhecidas()).isEqualTo(1);
        assertThat(resposta.totalJogadores()).isEqualTo(1);
        assertThat(resposta.situacao()).isEqualTo("BUSCAR_REFORCOS");
    }

    private void assertRecusa(EscalacaoRequestDTO request, String trecho) {
        assertThatThrownBy(() -> useCase.escalar(request))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining(trecho);
        verify(escalacaoRepository, never()).save(any());
    }

    private EscalacaoRequestDTO request(List<Jogador> jogadores, int qtdTitulares, String formacao) {
        List<Long> todos = jogadores.stream().map(Jogador::getId).toList();
        return new EscalacaoRequestDTO(
                todos.subList(0, qtdTitulares), todos.subList(qtdTitulares, todos.size()), formacao);
    }

    private List<Long> ids(long de, long ate) {
        return LongStream.rangeClosed(de, ate).boxed().toList();
    }

    private void stubJogadores(List<Jogador> jogadores) {
        when(jogadorRepository.findAllById(any())).thenReturn(jogadores);
    }

    private List<Jogador> elenco(String[] titulares, String[] reservas) {
        return elenco(Arrays.asList(titulares), reservas);
    }

    private List<Jogador> elenco(List<String> titulares, String[] reservas) {
        List<String> posicoes = new ArrayList<>(titulares);
        posicoes.addAll(Arrays.asList(reservas));
        List<Jogador> jogadores = new ArrayList<>();
        for (int i = 0; i < posicoes.size(); i++) {
            Jogador jogador = new Jogador("J" + i, posicoes.get(i), 70, false, false, clube);
            ReflectionTestUtils.setField(jogador, "id", (long) (i + 1));
            jogadores.add(jogador);
        }
        return jogadores;
    }
}
