package com.futmaneger.application.usecase.simulacao;

import com.futmaneger.application.dto.JogadorPartidaResponseDTO;
import com.futmaneger.application.usecase.escalacao.FormacaoTatica;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.entity.PosicaoJogador;
import com.futmaneger.infrastructure.config.MotorPartidaProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Motor de simulação de partidas. Os gols esperados de cada time vêm da força por setor
 * (ataque contra defesa adversária), da formação, do mando de campo e dos traços dos jogadores.
 * O número de gols é sorteado por uma distribuição de Poisson.
 */
@Service
public class MotorPartidaService {

    /** Titulares e formação de um time numa partida. */
    public record TimePartida(List<Jogador> titulares, String formacao) {}

    private enum Setor { GOLEIRO, DEFENSOR, MEIO_CAMPO, ATACANTE }

    private record Pesos(double ataqueAtacantes, double ataqueMeio,
                         double defesaDefensores, double defesaGoleiro, double defesaMeio,
                         double multAtaque, double multDefesa) {}

    private static final Pesos PESOS_442 = new Pesos(0.60, 0.40, 0.50, 0.25, 0.25, 1.00, 1.00);
    private static final Pesos PESOS_433 = new Pesos(0.70, 0.30, 0.50, 0.30, 0.20, 1.03, 0.97);
    private static final Pesos PESOS_352 = new Pesos(0.50, 0.50, 0.40, 0.25, 0.35, 1.00, 0.98);

    /** A força dos jogadores vai de 0 a 99. Com bônus, o teto fica em 100 para não distorcer a escala. */
    private static final double FORCA_MAXIMA = 100;
    private static final int CHUTES_POR_SERIE = 5;

    private final MotorPartidaProperties props;
    private final RandomGenerator random;

    @Autowired
    public MotorPartidaService(MotorPartidaProperties props) {
        this(props, RandomGenerator.getDefault());
    }

    public MotorPartidaService(MotorPartidaProperties props, RandomGenerator random) {
        this.props = props;
        this.random = random;
    }

    /** Sorteia os gols de {@code ataque} contra {@code defesa}. */
    public int sortearGols(TimePartida ataque, TimePartida defesa, boolean ataqueEmCasa) {
        return poisson(golsEsperados(ataque, defesa, ataqueEmCasa));
    }

    /**
     * Decide quem vence um empate que precisa de vencedor. A chance do mandante é proporcional
     * aos gols esperados de cada lado, então força e mando contam.
     */
    public boolean mandanteVenceDesempate(TimePartida mandante, TimePartida visitante) {
        double casa = golsEsperados(mandante, visitante, true);
        double fora = golsEsperados(visitante, mandante, false);
        return random.nextDouble() < casa / (casa + fora);
    }

    /** Gols de cada lado em uma prorrogação de 30 minutos: [mandante, visitante]. */
    public int[] sortearProrrogacao(TimePartida mandante, TimePartida visitante) {
        return new int[]{
                poisson(golsEsperados(mandante, visitante, true) / 3),
                poisson(golsEsperados(visitante, mandante, false) / 3)
        };
    }

    /**
     * Disputa de pênaltis em campo neutro: [time A, time B], nunca empatada. Cinco cobranças por
     * time, com encerramento antecipado quando um lado não alcança mais o outro, e depois cobranças
     * alternadas até haver diferença. A chance de converter depende dos jogadores de linha contra
     * o goleiro adversário e fica entre 60% e 90%.
     */
    public int[] sortearPenaltis(TimePartida timeA, TimePartida timeB) {
        double chanceA = chancePenalti(timeA, timeB);
        double chanceB = chancePenalti(timeB, timeA);
        int a = 0;
        int b = 0;
        for (int rodada = 1; rodada <= CHUTES_POR_SERIE; rodada++) {
            if (random.nextDouble() < chanceA) a++;
            int restantesA = CHUTES_POR_SERIE - rodada;
            int restantesB = CHUTES_POR_SERIE - rodada + 1;
            if (a > b + restantesB || b > a + restantesA) break;
            if (random.nextDouble() < chanceB) b++;
            if (a > b + restantesA || b > a + restantesA) break;
        }
        while (a == b) {
            if (random.nextDouble() < chanceA) a++;
            if (random.nextDouble() < chanceB) b++;
        }
        return new int[]{a, b};
    }

    private double chancePenalti(TimePartida cobrador, TimePartida adversario) {
        double soma = 0;
        int quantidade = 0;
        for (Jogador jogador : cobrador.titulares()) {
            if (setor(jogador) != Setor.GOLEIRO) {
                soma += forcaEfetiva(jogador, false);
                quantidade++;
            }
        }
        double linha = quantidade == 0 ? media(cobrador, false, Setor.MEIO_CAMPO) : soma / quantidade;
        double goleiro = media(adversario, false, Setor.GOLEIRO);
        return Math.max(0.6, Math.min(0.9, 0.75 + 0.003 * (linha - goleiro)));
    }

    /** Gols esperados do time {@code ataque} contra {@code defesa}. */
    public double golsEsperados(TimePartida ataque, TimePartida defesa, boolean ataqueEmCasa) {
        double forcaAtaque = forcaAtaque(ataque, ataqueEmCasa);
        double forcaDefesa = forcaDefesa(defesa, !ataqueEmCasa);
        double mando = ataqueEmCasa ? props.getBonusMando() : -props.getBonusMando();
        double lambda = props.getGolsBasePorTime()
                * Math.exp(props.getSensibilidadeForca() * (forcaAtaque - forcaDefesa + mando));
        return Math.max(props.getMinimoGolsEsperados(), Math.min(props.getMaximoGolsEsperados(), lambda));
    }

    /** Gera gols, cartões e notas de todos os titulares, mandante primeiro. */
    public List<JogadorPartidaResponseDTO> gerarDesempenhos(TimePartida mandante, TimePartida visitante,
                                                            int golsMandante, int golsVisitante) {
        double pressaoSobreMandante = pressao(golsEsperados(visitante, mandante, false));
        double pressaoSobreVisitante = pressao(golsEsperados(mandante, visitante, true));
        List<JogadorPartidaResponseDTO> resultado = new ArrayList<>();
        resultado.addAll(desempenhos(mandante, true, golsMandante, golsVisitante, pressaoSobreMandante));
        resultado.addAll(desempenhos(visitante, false, golsVisitante, golsMandante, pressaoSobreVisitante));
        return resultado;
    }

    private List<JogadorPartidaResponseDTO> desempenhos(TimePartida time, boolean emCasa, int golsPro,
                                                        int golsContra, double pressao) {
        List<Jogador> titulares = time.titulares();
        double[] forcas = new double[titulares.size()];
        double[] pesosGol = new double[titulares.size()];
        double somaForcas = 0;
        double somaPesos = 0;
        for (int i = 0; i < forcas.length; i++) {
            forcas[i] = forcaEfetiva(titulares.get(i), emCasa);
            pesosGol[i] = pesoGol(setor(titulares.get(i)), forcas[i]);
            somaForcas += forcas[i];
            somaPesos += pesosGol[i];
        }
        double mediaForca = somaForcas / forcas.length;

        int[] gols = new int[forcas.length];
        for (int g = 0; g < golsPro; g++) {
            gols[sortearIndice(pesosGol, somaPesos)]++;
        }

        double pontosResultado = golsPro > golsContra ? 0.4 : golsPro < golsContra ? -0.3 : 0;
        List<JogadorPartidaResponseDTO> lista = new ArrayList<>();
        for (int i = 0; i < forcas.length; i++) {
            Jogador jogador = titulares.get(i);
            Setor setor = setor(jogador);
            // Expulsão direta substitui o amarelo, evitando os dois cartões no mesmo jogador.
            int vermelho = random.nextDouble() < chanceVermelho(setor) * pressao ? 1 : 0;
            int amarelo = vermelho == 0 && random.nextDouble() < chanceAmarelo(setor) * pressao ? 1 : 0;
            double nota = 6.0
                    + (random.nextDouble() - 0.5) * 2.4
                    + gols[i] * 1.2
                    + pontosResultado
                    + (forcas[i] - mediaForca) * 0.03
                    - amarelo * 0.3
                    - vermelho * 1.5;
            if (setor == Setor.GOLEIRO || setor == Setor.DEFENSOR) {
                nota += golsContra == 0 ? 0.6 : -Math.min(golsContra, 3) * 0.25;
            }
            nota = Math.round(Math.min(10, Math.max(3, nota)) * 10.0) / 10.0;
            lista.add(new JogadorPartidaResponseDTO(jogador.getId(), jogador.getNome(), nota, gols[i], amarelo, vermelho));
        }
        return lista;
    }

    private double forcaAtaque(TimePartida time, boolean emCasa) {
        Pesos pesos = pesos(time.formacao());
        double ataque = media(time, emCasa, Setor.ATACANTE);
        double meio = media(time, emCasa, Setor.MEIO_CAMPO);
        return (ataque * pesos.ataqueAtacantes() + meio * pesos.ataqueMeio()) * pesos.multAtaque();
    }

    private double forcaDefesa(TimePartida time, boolean emCasa) {
        Pesos pesos = pesos(time.formacao());
        double defensores = media(time, emCasa, Setor.DEFENSOR);
        double goleiro = media(time, emCasa, Setor.GOLEIRO);
        double meio = media(time, emCasa, Setor.MEIO_CAMPO);
        return (defensores * pesos.defesaDefensores() + goleiro * pesos.defesaGoleiro()
                + meio * pesos.defesaMeio()) * pesos.multDefesa();
    }

    /** Média do setor. Se o time não tem jogador no setor, usa a média geral dos titulares. */
    private double media(TimePartida time, boolean emCasa, Setor setor) {
        double soma = 0;
        int quantidade = 0;
        double somaGeral = 0;
        for (Jogador jogador : time.titulares()) {
            double forca = forcaEfetiva(jogador, emCasa);
            somaGeral += forca;
            if (setor(jogador) == setor) {
                soma += forca;
                quantidade++;
            }
        }
        if (quantidade > 0) {
            return soma / quantidade;
        }
        return time.titulares().isEmpty() ? 0 : somaGeral / time.titulares().size();
    }

    private double forcaEfetiva(Jogador jogador, boolean emCasa) {
        double forca = jogador.getForca();
        if (jogador.isDiferenciado()) {
            forca += props.getBonusDiferenciado();
        }
        if (jogador.isIdentificacaoComClube()) {
            forca += props.getBonusIdentificacao() + (emCasa ? props.getBonusIdentificacaoEmCasa() : 0);
        }
        return Math.min(forca, FORCA_MAXIMA);
    }

    private Pesos pesos(String formacao) {
        return FormacaoTatica.de(formacao).map(f -> switch (f) {
            case F_4_4_2 -> PESOS_442;
            case F_4_3_3 -> PESOS_433;
            case F_3_5_2 -> PESOS_352;
        }).orElse(PESOS_442);
    }

    private Setor setor(Jogador jogador) {
        return PosicaoJogador.de(jogador.getPosicao()).or(() -> PosicaoJogador.deLegado(jogador.getPosicao())).map(p -> switch (p) {
            case GOLEIRO -> Setor.GOLEIRO;
            case ZAGUEIRO, LATERAL -> Setor.DEFENSOR;
            case MEIO_CAMPO -> Setor.MEIO_CAMPO;
            case ATACANTE -> Setor.ATACANTE;
        }).orElse(Setor.MEIO_CAMPO);
    }

    private double pesoGol(Setor setor, double forca) {
        double base = switch (setor) {
            case ATACANTE -> 5.0;
            case MEIO_CAMPO -> 3.0;
            case DEFENSOR -> 1.0;
            case GOLEIRO -> 0.02;
        };
        double relativa = Math.max(forca, 1) / 60.0;
        return base * relativa * relativa;
    }

    private double chanceAmarelo(Setor setor) {
        return switch (setor) {
            case DEFENSOR -> 0.22;
            case MEIO_CAMPO -> 0.20;
            case ATACANTE -> 0.12;
            case GOLEIRO -> 0.05;
        };
    }

    private double chanceVermelho(Setor setor) {
        return switch (setor) {
            case DEFENSOR -> 0.035;
            case MEIO_CAMPO -> 0.025;
            case ATACANTE -> 0.02;
            case GOLEIRO -> 0.01;
        };
    }

    /** Quanto mais o adversário ameaça, mais faltas o time comete. */
    private double pressao(double golsEsperadosAdversario) {
        double relativa = golsEsperadosAdversario / props.getGolsBasePorTime();
        return Math.max(0.7, Math.min(1.4, relativa));
    }

    private int sortearIndice(double[] pesos, double soma) {
        double alvo = random.nextDouble() * soma;
        double acumulado = 0;
        for (int i = 0; i < pesos.length; i++) {
            acumulado += pesos[i];
            if (alvo < acumulado) {
                return i;
            }
        }
        return pesos.length - 1;
    }

    private int poisson(double lambda) {
        double limite = Math.exp(-lambda);
        int k = 0;
        double produto = 1;
        do {
            k++;
            produto *= random.nextDouble();
        } while (produto > limite);
        return k - 1;
    }
}
