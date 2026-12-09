package com.futmaneger.application.usecase.simulacao;

import com.futmaneger.application.dto.SimulacaoRequestDTO;
import com.futmaneger.application.dto.SimulacaoResponseDTO;
import com.futmaneger.application.usecase.escalacao.EscalacaoPartidaService;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SimulacaoUseCase {

    private final ClubeJpaRepository clubeRepository;
    private final EscalacaoRepository escalacaoRepository;
    private final PartidaRepository partidaRepository;
    private final EscalacaoPartidaService escalacaoPartidaService;

    public SimulacaoUseCase(
            ClubeJpaRepository clubeRepository,
            EscalacaoRepository escalacaoRepository,
            PartidaRepository partidaRepository,
            EscalacaoPartidaService escalacaoPartidaService) {
        this.clubeRepository = clubeRepository;
        this.escalacaoRepository = escalacaoRepository;
        this.partidaRepository = partidaRepository;
        this.escalacaoPartidaService = escalacaoPartidaService;
    }

    @Transactional
    public SimulacaoResponseDTO simular(SimulacaoRequestDTO request) {
        ClubeEntity mandante = buscarClube(request.clubeMandanteId());
        ClubeEntity visitante = buscarClube(request.clubeVisitanteId());

        EscalacaoEntity escalacaoMandante = buscarEscalacaoMandante(
                request.escalacaoMandanteId(), mandante);
        EscalacaoEntity escalacaoVisitante = buscarOuGerarEscalacaoVisitante(visitante);

        int golsMandante = calcularGols(escalacaoMandante, escalacaoVisitante);
        int golsVisitante = calcularGols(escalacaoVisitante, escalacaoMandante);
        PartidaEntity.Resultado resultado = determinarResultado(golsMandante, golsVisitante);

        salvarPartida(mandante, visitante, golsMandante, golsVisitante, resultado);

        return new SimulacaoResponseDTO(
                mandante.getNome(),
                golsMandante,
                visitante.getNome(),
                golsVisitante,
                resultado.name(),
                List.of(), List.of(), List.of(), null, List.of(), List.of()
        );
    }

    private ClubeEntity buscarClube(Long id) {
        return clubeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Clube não encontrado: " + id));
    }

    private EscalacaoEntity buscarEscalacaoMandante(Long id, ClubeEntity mandante) {
        EscalacaoEntity escalacao = escalacaoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Escalação do mandante não encontrada"));
        return escalacaoPartidaService.validar(escalacao, mandante);
    }

    private EscalacaoEntity buscarOuGerarEscalacaoVisitante(ClubeEntity visitante) {
        if (visitante.getTecnico() != null) {
            EscalacaoEntity escalacao = escalacaoRepository
                    .findTopByClubeOrderByDataHoraDesc(visitante)
                    .orElseThrow(() -> new RuntimeException("Escalação do visitante não encontrada"));
            return escalacaoPartidaService.validar(escalacao, visitante);
        }
        return escalacaoRepository.save(escalacaoPartidaService.gerarAutomatica(visitante));
    }

    private double calcularMedia(EscalacaoEntity escalacao) {
        return escalacao.getJogadores().stream()
                .filter(j -> j.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR)
                .mapToInt(j -> j.getJogador().getForca())
                .average()
                .orElse(0);
    }

    private int calcularGols(EscalacaoEntity ataque, EscalacaoEntity defesa) {
        double mediaAtaque = calcularMedia(ataque);
        double mediaDefesa = calcularMedia(defesa);
        double diff = mediaAtaque - mediaDefesa;

        if (diff > 10) return new Random().nextInt(3, 6); // goleada
        if (diff > 5) return new Random().nextInt(2, 4);
        return new Random().nextInt(0, 2); // equilibrado
    }

    private PartidaEntity.Resultado determinarResultado(int golsMandante, int golsVisitante) {
        if (golsMandante > golsVisitante) return PartidaEntity.Resultado.VITORIA_MANDANTE;
        if (golsMandante < golsVisitante) return PartidaEntity.Resultado.VITORIA_VISITANTE;
        return PartidaEntity.Resultado.EMPATE;
    }

    private void salvarPartida(ClubeEntity mandante, ClubeEntity visitante, int golsMandante, int golsVisitante, PartidaEntity.Resultado resultado) {
        PartidaEntity partida = new PartidaEntity();
        partida.setClubeMandante(mandante);
        partida.setClubeVisitante(visitante);
        partida.setGolsMandante(golsMandante);
        partida.setGolsVisitante(golsVisitante);
        partida.setResultado(resultado);
        partida.setDataHora(LocalDateTime.now());
        partidaRepository.save(partida);
    }
}
