package com.futmaneger.application.usecase.rodadas;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.diretoria.DiretoriaEventosPublisher;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FormatoFase;
import com.futmaneger.infrastructure.persistence.entity.ParticipanteFaseEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.entity.RodadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ParticipanteFaseRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.RodadaRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GerarMataMataConfiguravelUseCase {

    private final FaseCampeonatoRepository faseRepository;
    private final ParticipanteFaseRepository participanteFaseRepository;
    private final PartidaMataMataRepository partidaRepository;
    private final RodadaRepository rodadaRepository;
    private final ConfrontoMataMataService confrontoService;
    private final DiretoriaEventosPublisher diretoriaEventos;

    public GerarMataMataConfiguravelUseCase(FaseCampeonatoRepository faseRepository,
                                            ParticipanteFaseRepository participanteFaseRepository,
                                            PartidaMataMataRepository partidaRepository,
                                            RodadaRepository rodadaRepository,
                                            ConfrontoMataMataService confrontoService,
                                            DiretoriaEventosPublisher diretoriaEventos) {
        this.faseRepository = faseRepository;
        this.participanteFaseRepository = participanteFaseRepository;
        this.partidaRepository = partidaRepository;
        this.rodadaRepository = rodadaRepository;
        this.confrontoService = confrontoService;
        this.diretoriaEventos = diretoriaEventos;
    }

    public boolean possuiFasesConfiguradas(CampeonatoEntity campeonato) {
        return !faseRepository.findByCampeonatoOrderByOrdem(campeonato).isEmpty();
    }

    public boolean existeProximaFase(EdicaoCampeonatoEntity edicao) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        FaseCampeonatoEntity faseAtual = faseAtualComPartidas(edicao, fases);
        if (faseAtual == null) {
            return !fases.isEmpty();
        }
        return fases.stream().anyMatch(f -> f.getOrdem() > faseAtual.getOrdem());
    }

    public ClubeEntity campeao(EdicaoCampeonatoEntity edicao) {
        ConfrontoMataMataService.ResultadoConfronto decisao = resultadoFinal(edicao);
        return decisao == null ? null : decisao.vencedor();
    }

    /** Resultado do confronto da final: campeao (vencedor) e vice (perdedor). */
    public ConfrontoMataMataService.ResultadoConfronto resultadoFinal(EdicaoCampeonatoEntity edicao) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        FaseCampeonatoEntity ultima = faseAtualComPartidas(edicao, fases);
        if (ultima == null) {
            return null;
        }
        List<ConfrontoMataMataService.ResultadoConfronto> resultados = resultadosDaFase(edicao, ultima);
        return resultados.isEmpty() ? null : resultados.get(0);
    }

    private FaseCampeonatoEntity faseAtualComPartidas(EdicaoCampeonatoEntity edicao, List<FaseCampeonatoEntity> fases) {
        FaseCampeonatoEntity faseAtual = null;
        for (FaseCampeonatoEntity fase : fases) {
            if (partidaRepository.existsByEdicaoAndOrdemFase(edicao, fase.getOrdem())) {
                faseAtual = fase;
            }
        }
        return faseAtual;
    }

    @Transactional
    public void gerarPrimeiraFase(EdicaoCampeonatoEntity edicao) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        if (fases.isEmpty()) {
            throw new DadosInvalidosException("O campeonato não possui fases configuradas");
        }

        FaseCampeonatoEntity primeira = fases.get(0);
        List<ClubeEntity> entrantes = entrantesDaFase(edicao, primeira.getOrdem());
        if (entrantes.size() < 2) {
            throw new DadosInvalidosException(
                    "Não há participantes suficientes para iniciar a fase " + primeira.getNome());
        }

        gerarPartidasDaFase(edicao, primeira, entrantes);
    }

    @Transactional
    public void gerarProximaFase(EdicaoCampeonatoEntity edicao) {
        List<FaseCampeonatoEntity> fases = faseRepository.findByCampeonatoOrderByOrdem(edicao.getCampeonato());
        if (fases.isEmpty()) {
            throw new DadosInvalidosException("O campeonato não possui fases configuradas");
        }

        FaseCampeonatoEntity faseAtual = null;
        for (FaseCampeonatoEntity fase : fases) {
            if (partidaRepository.existsByEdicaoAndOrdemFase(edicao, fase.getOrdem())) {
                faseAtual = fase;
            }
        }

        if (faseAtual == null) {
            gerarPrimeiraFase(edicao);
            return;
        }

        FaseCampeonatoEntity proxima = null;
        for (FaseCampeonatoEntity fase : fases) {
            if (fase.getOrdem() > faseAtual.getOrdem()) {
                proxima = fase;
                break;
            }
        }

        if (proxima == null) {
            return;
        }

        List<ConfrontoMataMataService.ResultadoConfronto> resultadosDaFaseAtual = resultadosDaFase(edicao, faseAtual);
        List<ClubeEntity> vencedores = resultadosDaFaseAtual.stream()
                .map(ConfrontoMataMataService.ResultadoConfronto::vencedor)
                .toList();
        resultadosDaFaseAtual.forEach(r ->
                diretoriaEventos.participanteEliminado(edicao.getId(), r.perdedor().getId()));
        List<ClubeEntity> entrantes = entrantesDaFase(edicao, proxima.getOrdem());

        List<ClubeEntity> participantes = new ArrayList<>();
        participantes.addAll(vencedores);
        participantes.addAll(entrantes);

        if (participantes.size() < 2) {
            return;
        }

        gerarPartidasDaFase(edicao, proxima, participantes);
    }

    private List<ClubeEntity> entrantesDaFase(EdicaoCampeonatoEntity edicao, int ordem) {
        return participanteFaseRepository.findByEdicaoAndOrdemEntrada(edicao, ordem).stream()
                .map(ParticipanteFaseEntity::getClube)
                .toList();
    }

    private void gerarPartidasDaFase(EdicaoCampeonatoEntity edicao, FaseCampeonatoEntity fase,
                                     List<ClubeEntity> clubes) {
        int ultimaRodada = rodadaRepository.findMaxNumeroByEdicao(edicao).orElse(0);

        RodadaEntity rodada = new RodadaEntity();
        rodada.setNumero(ultimaRodada + 1);
        rodada.setEdicao(edicao);
        rodada.setFinalizada(false);
        rodada = rodadaRepository.save(rodada);

        List<PartidaMataMataEntity> partidas = new ArrayList<>();
        int confronto = 1;

        for (int i = 0; i + 1 < clubes.size(); i += 2) {
            ClubeEntity casa = clubes.get(i);
            ClubeEntity fora = clubes.get(i + 1);

            partidas.add(novaPartida(edicao, fase, rodada, casa, fora, confronto, false));

            if (fase.getFormato() == FormatoFase.IDA_E_VOLTA) {
                partidas.add(novaPartida(edicao, fase, rodada, fora, casa, confronto, true));
            }

            confronto++;
        }

        partidaRepository.saveAll(partidas);
    }

    private PartidaMataMataEntity novaPartida(EdicaoCampeonatoEntity edicao, FaseCampeonatoEntity fase,
                                              RodadaEntity rodada, ClubeEntity casa, ClubeEntity fora,
                                              int confronto, boolean jogoDeVolta) {
        PartidaMataMataEntity partida = new PartidaMataMataEntity();
        partida.setClubeMandante(casa);
        partida.setClubeVisitante(fora);
        partida.setEdicao(edicao);
        partida.setOrdemFase(fase.getOrdem());
        partida.setConfronto(confronto);
        partida.setJogoDeVolta(jogoDeVolta);
        partida.setFinalizada(false);
        partida.setGolsMandante(0);
        partida.setGolsVisitante(0);
        partida.setRodada(rodada);
        return partida;
    }


    private List<ConfrontoMataMataService.ResultadoConfronto> resultadosDaFase(EdicaoCampeonatoEntity edicao,
                                                                              FaseCampeonatoEntity fase) {
        List<PartidaMataMataEntity> partidas =
                partidaRepository.findByEdicaoAndOrdemFase(edicao, fase.getOrdem());

        List<ConfrontoMataMataService.ResultadoConfronto> resultados = new ArrayList<>();
        if (partidas.isEmpty()) {
            return resultados;
        }

        int maxConfronto = partidas.stream()
                .map(p -> p.getConfronto() == null ? 0 : p.getConfronto())
                .max(Integer::compareTo)
                .orElse(0);

        for (int c = 1; c <= maxConfronto; c++) {
            final int confronto = c;
            List<PartidaMataMataEntity> doConfronto = partidas.stream()
                    .filter(p -> p.getConfronto() != null && p.getConfronto() == confronto)
                    .toList();

            if (doConfronto.isEmpty()) {
                continue;
            }

            resultados.add(confrontoService.resolver(doConfronto));
        }

        return resultados;
    }
}