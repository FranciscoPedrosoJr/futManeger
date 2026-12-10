package com.futmaneger.simulacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.dto.JogadorPartidaResponseDTO;
import com.futmaneger.application.usecase.simulacao.MotorPartidaService;
import com.futmaneger.application.usecase.simulacao.MotorPartidaService.TimePartida;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.config.MotorPartidaProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MotorPartidaServiceTest {

    private static final int PARTIDAS = 20_000;

    private final MotorPartidaService motor = new MotorPartidaService(new MotorPartidaProperties(), new Random(7));

    private static TimePartida time(int forca, String formacao) {
        return time(forca, forca, forca, forca, formacao, false, false);
    }

    private static TimePartida time(int gol, int def, int meio, int ata, String formacao,
                                    boolean diferenciado, boolean identificado) {
        List<Jogador> titulares = new ArrayList<>();
        titulares.add(new Jogador("G", "GOLEIRO", gol, false, false, null));
        int[] qtd = switch (formacao) {
            case "4-3-3" -> new int[]{4, 3, 3};
            case "3-5-2" -> new int[]{3, 5, 2};
            default -> new int[]{4, 4, 2};
        };
        for (int i = 0; i < qtd[0]; i++) titulares.add(new Jogador("D" + i, "ZAGUEIRO", def, false, false, null));
        for (int i = 0; i < qtd[1]; i++) titulares.add(new Jogador("M" + i, "MEIO_CAMPO", meio, false, false, null));
        for (int i = 0; i < qtd[2]; i++) {
            titulares.add(new Jogador("A" + i, "ATACANTE", ata, diferenciado, identificado, null));
        }
        return new TimePartida(titulares, formacao);
    }

    private double mediaGols(TimePartida ataque, TimePartida defesa, boolean emCasa) {
        long total = 0;
        for (int i = 0; i < PARTIDAS; i++) total += motor.sortearGols(ataque, defesa, emCasa);
        return (double) total / PARTIDAS;
    }

    @Test
    void timesIguaisFazemPoucoMaisDeDoisGolsEPlacaresVariados() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-4-2");
        int[] distribuicao = new int[8];
        long total = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            int gm = motor.sortearGols(a, b, true), gv = motor.sortearGols(b, a, false);
            total += gm + gv;
            distribuicao[Math.min(gm, 7)]++;
        }
        double media = (double) total / PARTIDAS;
        assertThat(media).isBetween(2.4, 3.0);
        assertThat(distribuicao[2]).isPositive();
        assertThat(distribuicao[3]).isPositive();
    }

    @Test
    void favoritoNemSempreVenceEAzaraoPodeFazerMaisDeUmGol() {
        TimePartida forte = time(80, "4-4-2"), fraco = time(70, "4-4-2");
        int vitoriasFavorito = 0, vitoriasAzarao = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            int f = motor.sortearGols(forte, fraco, true), z = motor.sortearGols(fraco, forte, false);
            if (f > z) vitoriasFavorito++;
            if (z > f) vitoriasAzarao++;
        }
        assertThat(vitoriasFavorito).isGreaterThan(vitoriasAzarao);
        assertThat(vitoriasAzarao).isGreaterThan(PARTIDAS / 20);
    }

    @Test
    void mandanteFazMaisGolsQueVisitanteComForcasIguais() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-4-2");
        assertThat(mediaGols(a, b, true)).isGreaterThan(mediaGols(b, a, false) + 0.2);
    }

    @Test
    void ataqueMelhorGeraMaisGolsEDefesaMelhorGeraMenos() {
        TimePartida base = time(70, "4-4-2");
        TimePartida bomAtaque = time(70, 70, 70, 85, "4-4-2", false, false);
        TimePartida boaDefesa = time(85, 85, 70, 70, "4-4-2", false, false);
        assertThat(mediaGols(bomAtaque, base, true)).isGreaterThan(mediaGols(base, base, true) + 0.2);
        assertThat(mediaGols(base, boaDefesa, true)).isLessThan(mediaGols(base, base, true) - 0.2);
    }

    @Test
    void formacaoAlteraOResultado() {
        TimePartida defesaBase = time(70, "4-4-2");
        TimePartida ofensivo = time(70, 65, 70, 80, "4-3-3", false, false);
        TimePartida equilibrado = time(70, 65, 70, 80, "4-4-2", false, false);
        assertThat(mediaGols(ofensivo, defesaBase, true))
                .isGreaterThan(mediaGols(equilibrado, defesaBase, true));
    }

    @Test
    void tracosDiferenciadoEIdentificacaoAumentamOsGols() {
        TimePartida base = time(70, "4-4-2");
        TimePartida comTracos = time(70, 70, 70, 70, "4-4-2", true, true);
        assertThat(mediaGols(comTracos, base, true)).isGreaterThan(mediaGols(base, base, true) + 0.05);
    }

    @Test
    void goleiroQuaseNuncaMarcaEAtacanteMarcaMaisQueDefensor() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-4-2");
        int golsGoleiro = 0, golsAtacantes = 0, golsDefensores = 0;
        for (int i = 0; i < 3000; i++) {
            for (JogadorPartidaResponseDTO j : motor.gerarDesempenhos(a, b, 3, 3)) {
                if (j.nome().equals("G")) golsGoleiro += j.gols();
                else if (j.nome().startsWith("A")) golsAtacantes += j.gols();
                else if (j.nome().startsWith("D")) golsDefensores += j.gols();
            }
        }
        assertThat(golsAtacantes).isGreaterThan(golsDefensores);
        assertThat(golsGoleiro).isLessThan(golsAtacantes / 100);
    }

    @Test
    void desempateFavorecePrimeiroOMelhorTimeEMandante() {
        TimePartida forte = time(80, "4-4-2"), fraco = time(70, "4-4-2");
        int mandanteForte = 0, mandanteFraco = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            if (motor.mandanteVenceDesempate(forte, fraco)) mandanteForte++;
            if (motor.mandanteVenceDesempate(fraco, forte)) mandanteFraco++;
        }
        assertThat(mandanteForte).isGreaterThan(mandanteFraco);
        assertThat(mandanteFraco).isGreaterThan(PARTIDAS / 10);
        assertThat(mandanteForte).isLessThan(PARTIDAS * 9 / 10);
    }

    @Test
    void calibracaoNaEscalaRealDeForca() {
        // Escala real de força: 0 a 99. Diferença de 10 pontos entre as médias dos times.
        TimePartida forte = time(70, "4-4-2"), fraco = time(60, "4-4-2");
        double vitoriaDez = taxaVitoriaDoMandante(forte, fraco);
        assertThat(vitoriaDez).isBetween(0.55, 0.80);

        // Diferença de 25 pontos: favorito domina, mas não vence sempre.
        double vitoriaVinteCinco = taxaVitoriaDoMandante(time(85, "4-4-2"), time(60, "4-4-2"));
        assertThat(vitoriaVinteCinco).isBetween(0.80, 0.98);
        assertThat(vitoriaVinteCinco).isGreaterThan(vitoriaDez);
    }

    @Test
    void bonusDeTodosOsJogadoresComTracosFicaLimitado() {
        // Elenco inteiro diferenciado e identificado contra elenco médio: vantagem relevante, sem anular a partida.
        TimePartida tracos = new TimePartida(time(70, "4-4-2").titulares().stream()
                .map(j -> new Jogador(j.getNome(), j.getPosicao(), j.getForca(), true, true, null)).toList(), "4-4-2");
        double vitorias = taxaVitoriaDoMandante(tracos, time(70, "4-4-2"));
        assertThat(vitorias).isBetween(0.5, 0.85);
    }

    private double taxaVitoriaDoMandante(TimePartida mandante, TimePartida visitante) {
        int vitorias = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            if (motor.sortearGols(mandante, visitante, true) > motor.sortearGols(visitante, mandante, false)) vitorias++;
        }
        return (double) vitorias / PARTIDAS;
    }

    @Test
    void penaltisNuncaEmpatamEFavorecemLevementeOMelhorTime() {
        TimePartida forte = time(85, "4-4-2"), fraco = time(60, "4-4-2");
        int vitoriasForte = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            int[] placar = motor.sortearPenaltis(forte, fraco);
            assertThat(placar[0]).isNotEqualTo(placar[1]);
            assertThat(placar[0]).isNotNegative();
            assertThat(placar[1]).isNotNegative();
            if (placar[0] > placar[1]) vitoriasForte++;
        }
        double taxa = (double) vitoriasForte / PARTIDAS;
        assertThat(taxa).isBetween(0.52, 0.80);
    }

    @Test
    void prorrogacaoGeraPoucosGolsEPodeTerGols() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-4-2");
        long total = 0;
        int comGols = 0;
        for (int i = 0; i < PARTIDAS; i++) {
            int[] p = motor.sortearProrrogacao(a, b);
            total += p[0] + p[1];
            if (p[0] + p[1] > 0) comGols++;
        }
        double media = (double) total / PARTIDAS;
        assertThat(media).isBetween(0.6, 1.2);
        assertThat(comGols).isBetween(PARTIDAS / 3, PARTIDAS * 3 / 4);
    }

    @Test
    void jogadorNaoRecebeAmareloEVermelhoJuntos() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-4-2");
        for (int i = 0; i < 2000; i++) {
            assertThat(motor.gerarDesempenhos(a, b, 1, 1))
                    .noneMatch(j -> j.cartoesAmarelos() > 0 && j.cartoesVermelhos() > 0);
        }
    }

    @Test
    void propriedadesInvalidasSaoRejeitadas() {
        MotorPartidaProperties props = new MotorPartidaProperties();
        props.setGolsBasePorTime(0);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> org.springframework.test.util.ReflectionTestUtils.invokeMethod(props, "validar"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void desempenhosRespeitamPlacarENotasFicamNaEscala() {
        TimePartida a = time(70, "4-4-2"), b = time(70, "4-3-3");
        List<JogadorPartidaResponseDTO> lista = motor.gerarDesempenhos(a, b, 2, 1);
        assertThat(lista).hasSize(22);
        assertThat(lista.subList(0, 11).stream().mapToInt(JogadorPartidaResponseDTO::gols).sum()).isEqualTo(2);
        assertThat(lista.subList(11, 22).stream().mapToInt(JogadorPartidaResponseDTO::gols).sum()).isEqualTo(1);
        assertThat(lista).allSatisfy(j -> assertThat(j.nota()).isBetween(3.0, 10.0));
    }
}
