package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.PartidaEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/** Deriva sequencias de resultado das partidas finalizadas, sem coluna propria. */
@Service
public class HistoricoResultadosService {

    private record Jogo(LocalDate data, long id, boolean derrota) { }

    private final PartidaRepository partidaRepository;
    private final PartidaMataMataRepository mataMataRepository;

    public HistoricoResultadosService(PartidaRepository partidaRepository,
                                      PartidaMataMataRepository mataMataRepository) {
        this.partidaRepository = partidaRepository;
        this.mataMataRepository = mataMataRepository;
    }

    /** Conta derrotas consecutivas, da partida mais recente para tras, ate {@code limite}. */
    public int derrotasSeguidas(Long clubeId, int limite) {
        if (limite <= 0) {
            return 0;
        }
        List<Jogo> jogos = new ArrayList<>();
        for (PartidaEntity p : partidaRepository.ultimasFinalizadasDoClube(clubeId, PageRequest.of(0, limite))) {
            boolean mandante = p.getClubeMandante().getId().equals(clubeId);
            int pro = mandante ? p.getGolsMandante() : p.getGolsVisitante();
            int contra = mandante ? p.getGolsVisitante() : p.getGolsMandante();
            jogos.add(new Jogo(dataDe(p.getDataRealizacao(), p.getDataProgramada()), p.getId(), contra > pro));
        }
        for (PartidaMataMataEntity p : mataMataRepository.ultimasFinalizadasDoClube(clubeId, PageRequest.of(0, limite))) {
            boolean a = p.getClubeA().getId().equals(clubeId);
            int pro = a ? p.getGolsClubeA() : p.getGolsClubeB();
            int contra = a ? p.getGolsClubeB() : p.getGolsClubeA();
            boolean derrota = contra > pro;
            if (pro == contra && p.isFoiParaPenaltis()) {
                derrota = (a ? p.getGolsPenaltisB() : p.getGolsPenaltisA())
                        > (a ? p.getGolsPenaltisA() : p.getGolsPenaltisB());
            }
            jogos.add(new Jogo(dataDe(p.getDataRealizacao(), p.getDataProgramada()), p.getId(), derrota));
        }
        jogos.sort(Comparator.comparing(Jogo::data).thenComparingLong(Jogo::id).reversed());
        int seguidas = 0;
        for (Jogo j : jogos) {
            if (!j.derrota() || seguidas >= limite) {
                break;
            }
            seguidas++;
        }
        return seguidas;
    }

    private LocalDate dataDe(LocalDate realizacao, LocalDate programada) {
        if (realizacao != null) {
            return realizacao;
        }
        return programada != null ? programada : LocalDate.EPOCH;
    }
}