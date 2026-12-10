package com.futmaneger.application.usecase.rodadas;

import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/**
 * Regra unica de confronto do mata-mata configuravel (jogo unico ou ida e volta).
 * Soma os jogos, define o vencedor pelo agregado e so decide por penaltis
 * depois do jogo decisivo (jogo unico ou jogo de volta).
 */
@Service
public class ConfrontoMataMataService {

    public record ResultadoConfronto(ClubeEntity vencedor, ClubeEntity perdedor,
                                     int golsVencedor, int golsPerdedor,
                                     boolean decididoNosPenaltis) {
    }

    private final PartidaMataMataRepository partidaRepository;

    public ConfrontoMataMataService(PartidaMataMataRepository partidaRepository) {
        this.partidaRepository = partidaRepository;
    }

    /** Jogos do confronto ao qual a partida pertence, incluindo a propria partida. */
    public List<PartidaMataMataEntity> partidasDoConfronto(PartidaMataMataEntity partida) {
        if (partida.getEdicao() == null || partida.getOrdemFase() == null || partida.getConfronto() == null) {
            return List.of(partida);
        }
        List<PartidaMataMataEntity> resultado = new ArrayList<>();
        for (PartidaMataMataEntity p : partidaRepository
                .findByEdicaoAndOrdemFase(partida.getEdicao(), partida.getOrdemFase())) {
            if (!partida.getConfronto().equals(p.getConfronto())) {
                continue;
            }
            resultado.add(Objects.equals(p.getId(), partida.getId()) ? partida : p);
        }
        if (resultado.stream().noneMatch(p -> p == partida)) {
            resultado.add(partida);
        }
        return resultado;
    }

    /** Verdadeiro quando a partida encerra o confronto (jogo unico ou volta). */
    public boolean isJogoDecisivo(PartidaMataMataEntity partida, List<PartidaMataMataEntity> confronto) {
        return partida.isJogoDeVolta() || confronto.size() == 1;
    }

    /**
     * Define os penaltis da partida, cujos gols ja devem estar preenchidos.
     * Penaltis so ocorrem no jogo decisivo e quando o agregado termina empatado.
     */
    public void definirPenaltisSeNecessario(PartidaMataMataEntity partida) {
        definirPenaltisSeNecessario(partida, this::sortearPenaltisAleatorios);
    }

    /**
     * Igual a {@link #definirPenaltisSeNecessario(PartidaMataMataEntity)}, mas o placar da disputa vem de
     * {@code sorteio}, que devolve [penaltis do clube A, penaltis do clube B] e só é chamado se houver disputa.
     */
    public void definirPenaltisSeNecessario(PartidaMataMataEntity partida, Supplier<int[]> sorteio) {
        partida.setFoiParaPenaltis(false);
        partida.setGolsPenaltisA(0);
        partida.setGolsPenaltisB(0);

        List<PartidaMataMataEntity> confronto = partidasDoConfronto(partida);
        if (!isJogoDecisivo(partida, confronto)) {
            return;
        }
        for (PartidaMataMataEntity p : confronto) {
            if (p != partida && !p.isFinalizada()) {
                throw new IllegalStateException(
                        "O jogo decisivo nao pode ser simulado antes dos demais jogos do confronto");
            }
        }
        int[] agregado = agregado(confronto);
        if (agregado[0] != agregado[1]) {
            return;
        }
        int[] penaltis = sorteio.get();
        if (penaltis[0] == penaltis[1]) {
            throw new IllegalStateException("Disputa de penaltis nao pode terminar empatada");
        }
        partida.setFoiParaPenaltis(true);
        partida.setGolsPenaltisA(penaltis[0]);
        partida.setGolsPenaltisB(penaltis[1]);
    }

    private int[] sortearPenaltisAleatorios() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int penaltisA = 3 + random.nextInt(3);
        int penaltisB;
        do {
            penaltisB = 3 + random.nextInt(3);
        } while (penaltisB == penaltisA);
        return new int[]{penaltisA, penaltisB};
    }

    /** Resolve o vencedor de um confronto ja finalizado pelo agregado e, se empatado, pelos penaltis. */
    public ResultadoConfronto resolver(List<PartidaMataMataEntity> confronto) {
        if (confronto.isEmpty()) {
            throw new IllegalArgumentException("Confronto sem partidas");
        }
        if (confronto.stream().anyMatch(p -> !p.isFinalizada())) {
            throw new IllegalStateException("Confronto ainda possui partidas nao finalizadas");
        }
        PartidaMataMataEntity ida = confronto.stream()
                .filter(p -> !p.isJogoDeVolta())
                .findFirst()
                .orElse(confronto.get(0));
        ClubeEntity casa = ida.getClubeA();
        ClubeEntity fora = ida.getClubeB();

        int[] agregado = agregado(confronto);
        int golsCasa = agregado[0];
        int golsFora = agregado[1];

        if (golsCasa != golsFora) {
            return golsCasa > golsFora
                    ? new ResultadoConfronto(casa, fora, golsCasa, golsFora, false)
                    : new ResultadoConfronto(fora, casa, golsFora, golsCasa, false);
        }

        PartidaMataMataEntity decisiva = confronto.stream()
                .filter(PartidaMataMataEntity::isJogoDeVolta)
                .findFirst()
                .orElse(ida);
        if (!decisiva.isFoiParaPenaltis()) {
            throw new IllegalStateException("Confronto empatado no agregado sem penaltis registrados");
        }
        int penaltisCasa = decisiva.isJogoDeVolta() ? decisiva.getGolsPenaltisB() : decisiva.getGolsPenaltisA();
        int penaltisFora = decisiva.isJogoDeVolta() ? decisiva.getGolsPenaltisA() : decisiva.getGolsPenaltisB();
        if (penaltisCasa == penaltisFora) {
            throw new IllegalStateException("Penaltis empatados no jogo decisivo");
        }
        return penaltisCasa > penaltisFora
                ? new ResultadoConfronto(casa, fora, golsCasa, golsFora, true)
                : new ResultadoConfronto(fora, casa, golsFora, golsCasa, true);
    }

    /** Gols agregados: [0] do clube mandante do jogo de ida, [1] do visitante do jogo de ida. */
    private int[] agregado(List<PartidaMataMataEntity> confronto) {
        int golsCasa = 0;
        int golsFora = 0;
        for (PartidaMataMataEntity p : confronto) {
            if (p.isJogoDeVolta()) {
                golsCasa += p.getGolsClubeB();
                golsFora += p.getGolsClubeA();
            } else {
                golsCasa += p.getGolsClubeA();
                golsFora += p.getGolsClubeB();
            }
        }
        return new int[]{golsCasa, golsFora};
    }
}
