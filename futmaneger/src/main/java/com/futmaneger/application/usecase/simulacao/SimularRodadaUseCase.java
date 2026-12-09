package com.futmaneger.application.usecase.simulacao;

import static com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity.TipoCampeonato.MATA_MATA;
import static com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS;

import com.futmaneger.application.dto.SimulacaoResponseDTO;
import com.futmaneger.application.dto.JogadorPartidaResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.financeiro.BilheteriaService;
import com.futmaneger.application.usecase.financeiro.PremiacaoService;
import com.futmaneger.application.usecase.financeiro.ReceitaInstitucionalService;
import com.futmaneger.infrastructure.config.FinanceiroProperties;
import com.futmaneger.application.usecase.financeiro.SalarioService;
import com.futmaneger.application.usecase.rodadas.ConfrontoMataMataService;
import com.futmaneger.application.usecase.rodadas.GerarMataMataConfiguravelUseCase;
import com.futmaneger.application.usecase.rodadas.GerarRodadasMataMataUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.entity.PartidaSimulavel;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.*;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.GrupoRepository;
import com.futmaneger.infrastructure.persistence.jpa.EstatisticaJogadorPartidaBatchRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import com.futmaneger.infrastructure.persistence.jpa.RodadaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SimularRodadaUseCase {

    private final RodadaRepository rodadaRepository;
    private final PartidaRepository partidaRepository;
    private final EscalacaoRepository escalacaoRepository;
    private final JogadorRepository jogadorRepository;
    private final TabelaCampeonatoRepository tabelaCampeonato;
    private final EdicaoCampeonatoRepository edicaoRepository;
    private final GerarRodadasMataMataUseCase gerarRodadasMataMataUseCase;
    private final ClubeParticipanteRepository clubeParticipanteRepository;
    private final GrupoRepository grupoRepository;
    private final PartidaMataMataRepository partidaMataMataRepository;
    private final EstatisticaJogadorPartidaBatchRepository estatisticaBatchRepository;
    private final GerarMataMataConfiguravelUseCase gerarMataMataConfiguravelUseCase;
    private final ConfrontoMataMataService confrontoMataMataService;
    private final PremiacaoService premiacaoService;
    private final BilheteriaService bilheteriaService;
    private final SalarioService salarioService;
    private final ReceitaInstitucionalService receitaInstitucionalService;
    private final FinanceiroProperties financeiroProperties;

    public SimularRodadaUseCase(
            RodadaRepository rodadaRepository,
            PartidaRepository partidaRepository,
            EscalacaoRepository escalacaoRepository,
            JogadorRepository jogadorRepository,
            TabelaCampeonatoRepository tabelaCampeonato,
            EdicaoCampeonatoRepository edicaoRepository,
            GerarRodadasMataMataUseCase gerarRodadasMataMataUseCase,
            ClubeParticipanteRepository clubeParticipanteRepository,
            GrupoRepository grupoRepository,
            PartidaMataMataRepository partidaMataMataRepository,
            EstatisticaJogadorPartidaBatchRepository estatisticaBatchRepository,
            GerarMataMataConfiguravelUseCase gerarMataMataConfiguravelUseCase,
            ConfrontoMataMataService confrontoMataMataService,
            PremiacaoService premiacaoService,
            BilheteriaService bilheteriaService,
            SalarioService salarioService,
            ReceitaInstitucionalService receitaInstitucionalService,
            FinanceiroProperties financeiroProperties
    ) {
        this.rodadaRepository = rodadaRepository;
        this.partidaRepository = partidaRepository;
        this.escalacaoRepository = escalacaoRepository;
        this.jogadorRepository = jogadorRepository;
        this.tabelaCampeonato = tabelaCampeonato;
        this.edicaoRepository = edicaoRepository;
        this.gerarRodadasMataMataUseCase = gerarRodadasMataMataUseCase;
        this.clubeParticipanteRepository = clubeParticipanteRepository;
        this.grupoRepository = grupoRepository;
        this.partidaMataMataRepository = partidaMataMataRepository;
        this.estatisticaBatchRepository = estatisticaBatchRepository;
        this.gerarMataMataConfiguravelUseCase = gerarMataMataConfiguravelUseCase;
        this.confrontoMataMataService = confrontoMataMataService;
        this.premiacaoService = premiacaoService;
        this.bilheteriaService = bilheteriaService;
        this.salarioService = salarioService;
        this.receitaInstitucionalService = receitaInstitucionalService;
        this.financeiroProperties = financeiroProperties;
    }

    @Transactional
    public List<SimulacaoResponseDTO> executar(Long edicaoId, Long rodadaId) {
        EdicaoCampeonatoEntity edicao = edicaoRepository.findById(edicaoId)
                .orElseThrow(() -> new NaoEncontradoException("Edição de campeonato não encontrada"));

        CampeonatoEntity campeonato = edicao.getCampeonato();

        if (gerarMataMataConfiguravelUseCase.possuiFasesConfiguradas(campeonato)) {
            return executarFaseConfiguravel(edicao, rodadaId);
        }

        RodadaEntity rodada = rodadaRepository.findByIdAndEdicaoIdWithFetch(rodadaId, edicaoId)
                .orElseThrow(() -> new NaoEncontradoException("Rodada não encontrada com id: " + rodadaId));

        List<? extends PartidaSimulavel> partidas;
        partidas = partidaRepository.buscarPorEdicaoERodada(edicao, Math.toIntExact(rodadaId));

        if (Boolean.TRUE.equals(edicao.getMataMataIniciado())) {
            partidas = partidaMataMataRepository.findByRodada(rodada);
        } else if (partidas.isEmpty()){
            partidas = rodada.getPartidas();
        } if (partidas.isEmpty()) {
            partidas = partidaRepository.buscarPorEdicaoERodada(edicao, Math.toIntExact(rodadaId));
        } if (partidas.isEmpty()){
            throw new NaoEncontradoException("Nenhuma partida cadastrada");
        }

        List<SimulacaoResponseDTO> resultados = new ArrayList<>();

        for (PartidaSimulavel partida : partidas) {
            if (partida.isFinalizada()) continue;

            resultados.add(simularPartidaNormal(edicao, campeonato, partida, true, null));
        }

        concluirRodadaNormal(edicao, campeonato, rodada);

        return resultados;
    }

    private SimulacaoResponseDTO simularPartidaNormal(EdicaoCampeonatoEntity edicao, CampeonatoEntity campeonato,
                                                      PartidaSimulavel partida, boolean escalacaoEstrita,
                                                      LocalDate dataRealizacao) {
        EscalacaoEntity escalacaoMandante = buscarOuGerarEscalacao(partida.getMandante(), escalacaoEstrita);
        EscalacaoEntity escalacaoVisitante = buscarOuGerarEscalacao(partida.getVisitante(), escalacaoEstrita);

        int golsMandante = calcularGols(escalacaoMandante, escalacaoVisitante);
        int golsVisitante = calcularGols(escalacaoVisitante, escalacaoMandante);

        if (Boolean.TRUE.equals(edicao.getMataMataIniciado()) && golsMandante == golsVisitante) {
            if (new Random().nextBoolean()) {
                golsMandante += 1 + new Random().nextInt(2);
            } else {
                golsVisitante += 1 + new Random().nextInt(2);
            }
            if (golsMandante == golsVisitante) {
                if (new Random().nextBoolean()) golsMandante++;
                else golsVisitante++;
            }
        }

        DetalhesPartida detalhes = gerarDetalhes(escalacaoMandante, escalacaoVisitante, golsMandante, golsVisitante);
        String resultado = determinarResultado(golsMandante, golsVisitante).name();

        partida.aplicarResultado(golsMandante, golsVisitante, resultado);
        registrarDataRealizacao(partida, dataRealizacao);

        if (partida instanceof PartidaEntity partidaNormal) {
            partidaRepository.save(partidaNormal);
        } else if (partida instanceof PartidaMataMataEntity partidaMataMata) {
            partidaMataMataRepository.save(partidaMataMata);
        }

        salvarEstatisticas(partida, detalhes);

        bilheteriaService.registrarBilheteria(partida.getMandante(), partida.getVisitante());

        Long grupoDefinido = null;

        if (MATA_MATA.equals(campeonato.getTipo())) {
            GrupoEntity grupoClube = grupoRepository.findByClubes_IdAndEdicao_Id(
                    partida.getMandante().getId(),
                    edicao.getId()
            ).orElse(null);

            if (grupoClube == null) {
                grupoClube = grupoRepository.findByClubes_IdAndEdicao_Id(
                        partida.getVisitante().getId(),
                        edicao.getId()
                ).orElse(null);
            }

            if (grupoClube != null) {
                grupoDefinido = grupoClube.getId();
            } else {
                throw new DadosInvalidosException(
                        "Não foi possível encontrar o grupo para o clube nesta partida (edição: "
                                + edicao.getId() + ")"
                );
            }
        }

        atualizarTabela(edicao, partida.getMandante(), golsMandante, golsVisitante,
                PartidaEntity.Resultado.valueOf(resultado), true, grupoDefinido);
        atualizarTabela(edicao, partida.getVisitante(), golsVisitante, golsMandante,
                PartidaEntity.Resultado.valueOf(resultado), false, grupoDefinido);

        return new SimulacaoResponseDTO(
                partida.getMandante().getNome(),
                golsMandante,
                partida.getVisitante().getNome(),
                golsVisitante,
                resultado,
                detalhes.golsMandante(), detalhes.golsVisitante(), detalhes.jogadores(), detalhes.melhorJogador(),
                detalhes.cartoesAmarelos(), detalhes.cartoesVermelhos()
        );
    }

    private void concluirRodadaNormal(EdicaoCampeonatoEntity edicao, CampeonatoEntity campeonato, RodadaEntity rodada) {
        rodada.setFinalizada(true);
        rodadaRepository.save(rodada);

        cobrarSalariosSeMes(edicao, rodada);

        if (isUltimaRodada(rodada, edicao) && PONTOS_CORRIDOS.equals(campeonato.getTipo())) {
            definirCampeaoPelaClassificacao(edicao);
            edicao.setEmAndamento(false);
        } else if (MATA_MATA.equals(campeonato.getTipo()) && isUltimaRodada(rodada, edicao) &&
                edicao.getFaseAtualMataMata() != PartidaMataMataEntity.FaseMataMata.FINAL) {
            gerarRodadasMataMataUseCase.gerarMataMata(edicao);
        } else if (edicao.getFaseAtualMataMata() == PartidaMataMataEntity.FaseMataMata.FINAL) {
            definirCampeaoPelaFinal(edicao);
        }
    }

    private List<SimulacaoResponseDTO> executarFaseConfiguravel(EdicaoCampeonatoEntity edicao, Long rodadaId) {
        RodadaEntity rodada = rodadaRepository.findByIdAndEdicaoIdWithFetch(rodadaId, edicao.getId())
                .orElseThrow(() -> new NaoEncontradoException("Rodada não encontrada com id: " + rodadaId));

        List<PartidaMataMataEntity> partidas = partidaMataMataRepository.findByRodada(rodada);
        if (partidas.isEmpty()) {
            throw new NaoEncontradoException("Nenhuma partida cadastrada para esta rodada");
        }

        List<SimulacaoResponseDTO> resultados = new ArrayList<>();

        for (PartidaMataMataEntity partida : partidas) {
            if (partida.isFinalizada()) {
                continue;
            }

            resultados.add(simularPartidaConfiguravel(partida, true, null));
        }

        concluirRodadaConfiguravel(edicao, rodada);

        return resultados;
    }

    private SimulacaoResponseDTO simularPartidaConfiguravel(PartidaMataMataEntity partida, boolean escalacaoEstrita,
                                                            LocalDate dataRealizacao) {
        EscalacaoEntity escalacaoMandante = buscarOuGerarEscalacao(partida.getMandante(), escalacaoEstrita);
        EscalacaoEntity escalacaoVisitante = buscarOuGerarEscalacao(partida.getVisitante(), escalacaoEstrita);

        int golsMandante = calcularGols(escalacaoMandante, escalacaoVisitante);
        int golsVisitante = calcularGols(escalacaoVisitante, escalacaoMandante);

        DetalhesPartida detalhes = gerarDetalhes(escalacaoMandante, escalacaoVisitante, golsMandante, golsVisitante);
        String resultado = determinarResultado(golsMandante, golsVisitante).name();

        partida.setGolsMandante(golsMandante);
        partida.setGolsVisitante(golsVisitante);

        confrontoMataMataService.definirPenaltisSeNecessario(partida);

        partida.setFinalizada(true);
        registrarDataRealizacao(partida, dataRealizacao);
        partidaMataMataRepository.save(partida);
        salvarEstatisticas(partida, detalhes);

        bilheteriaService.registrarBilheteria(partida.getMandante(), partida.getVisitante());

        return new SimulacaoResponseDTO(
                partida.getMandante().getNome(),
                golsMandante,
                partida.getVisitante().getNome(),
                golsVisitante,
                resultado,
                detalhes.golsMandante(), detalhes.golsVisitante(), detalhes.jogadores(), detalhes.melhorJogador(),
                detalhes.cartoesAmarelos(), detalhes.cartoesVermelhos()
        );
    }

    private void concluirRodadaConfiguravel(EdicaoCampeonatoEntity edicao, RodadaEntity rodada) {
        rodada.setFinalizada(true);
        rodadaRepository.save(rodada);

        cobrarSalariosSeMes(edicao, rodada);

        if (gerarMataMataConfiguravelUseCase.existeProximaFase(edicao)) {
            gerarMataMataConfiguravelUseCase.gerarProximaFase(edicao);
        } else {
            ConfrontoMataMataService.ResultadoConfronto decisao =
                    gerarMataMataConfiguravelUseCase.resultadoFinal(edicao);
            if (decisao != null) {
                encerrarEdicao(edicao, decisao.vencedor(), decisao.perdedor());
            }
        }
    }

    /**
     * Simula uma única partida agendada no calendário e, quando ela é a última
     * pendente da rodada, conclui a rodada (salários, campeão, próxima fase).
     * Reaproveita exatamente as mesmas regras da simulação por rodada.
     *
     * @param escalacaoEstrita quando true, clubes com técnico precisam ter escalação
     *                         cadastrada; quando false, uma escalação automática é usada.
     */
    @Transactional
    public ResultadoSimulacaoAgendada simularPartidaAgendada(
            Long edicaoId, Long partidaId, boolean partidaMataMata,
            boolean escalacaoEstrita, LocalDate dataRealizacao) {
        EdicaoCampeonatoEntity edicao = edicaoRepository.findById(edicaoId)
                .orElseThrow(() -> new NaoEncontradoException("Edição de campeonato não encontrada"));
        CampeonatoEntity campeonato = edicao.getCampeonato();
        boolean configuravel = gerarMataMataConfiguravelUseCase.possuiFasesConfiguradas(campeonato);

        PartidaSimulavel partida = partidaMataMata
                ? partidaMataMataRepository.findById(partidaId)
                .orElseThrow(() -> new NaoEncontradoException("Partida não encontrada com id: " + partidaId))
                : partidaRepository.findById(partidaId)
                .orElseThrow(() -> new NaoEncontradoException("Partida não encontrada com id: " + partidaId));

        if (partida.isFinalizada()) {
            throw new DadosInvalidosException("A partida já foi concluída e não pode ser simulada novamente");
        }

        SimulacaoResponseDTO resultado;
        RodadaEntity rodada;

        if (partida instanceof PartidaMataMataEntity partidaEliminatoria) {
            resultado = configuravel
                    ? simularPartidaConfiguravel(partidaEliminatoria, escalacaoEstrita, dataRealizacao)
                    : simularPartidaNormal(edicao, campeonato, partida, escalacaoEstrita, dataRealizacao);
            rodada = partidaEliminatoria.getRodada();
        } else {
            PartidaEntity partidaNormal = (PartidaEntity) partida;
            resultado = simularPartidaNormal(edicao, campeonato, partida, escalacaoEstrita, dataRealizacao);
            int numeroRodada = partidaNormal.getRodada();
            rodada = partidaNormal.getRodadaEntity() != null
                    ? partidaNormal.getRodadaEntity()
                    : rodadaRepository.findByNumeroAndEdicao(numeroRodada, edicao).orElse(null);
        }

        boolean rodadaCompleta = false;
        if (rodada != null && !Boolean.TRUE.equals(rodada.isFinalizada())) {
            boolean possuiPartidaPendente = partidaMataMata
                    ? partidaMataMataRepository.existsByRodadaAndFinalizadaFalse(rodada)
                    : partidaRepository.existsByRodadaEntityAndFinalizadaFalse(rodada);
            rodadaCompleta = !possuiPartidaPendente;
        }

        if (rodadaCompleta) {
            if (configuravel) {
                concluirRodadaConfiguravel(edicao, rodada);
            } else {
                concluirRodadaNormal(edicao, campeonato, rodada);
            }
        }

        return new ResultadoSimulacaoAgendada(resultado, rodadaCompleta);
    }

    private void registrarDataRealizacao(PartidaSimulavel partida, LocalDate data) {
        if (partida instanceof PartidaEntity partidaNormal) {
            if (data != null) {
                partidaNormal.setDataRealizacao(data);
            }
        } else if (partida instanceof PartidaMataMataEntity partidaEliminatoria) {
            LocalDate efetiva = data != null ? data : partidaEliminatoria.getDataProgramada();
            if (efetiva != null) {
                partidaEliminatoria.setDataRealizacao(efetiva);
            }
        }
    }

    private DetalhesPartida gerarDetalhes(EscalacaoEntity mandante, EscalacaoEntity visitante, int golsMandante, int golsVisitante) {
        List<Jogador> casa = titulares(mandante), fora = titulares(visitante);
        if (casa.isEmpty() || fora.isEmpty()) throw new DadosInvalidosException("Cada clube precisa ter ao menos um titular");
        Map<Jogador, int[]> eventos = new LinkedHashMap<>(); casa.forEach(j -> eventos.put(j, new int[3])); fora.forEach(j -> eventos.put(j, new int[3]));
        distribuirGols(casa, golsMandante, eventos); distribuirGols(fora, golsVisitante, eventos); Random random = new Random();
        List<JogadorPartidaResponseDTO> jogadores = eventos.entrySet().stream().map(entry -> { Jogador j = entry.getKey(); int[] e = entry.getValue(); e[1] = random.nextDouble() < .18 ? 1 : 0; e[2] = random.nextDouble() < .03 ? 1 : 0; double nota = Math.round(Math.min(10, Math.max(3, 5.5 + random.nextDouble() * 2.5 + e[0] * 1.25 - e[1] * .35 - e[2] * 1.5)) * 10.0) / 10.0; return new JogadorPartidaResponseDTO(j.getId(), j.getNome(), nota, e[0], e[1], e[2]); }).toList();
        return new DetalhesPartida(nomesPorGols(jogadores, casa), nomesPorGols(jogadores, fora), jogadores, jogadores.stream().max(Comparator.comparingDouble(JogadorPartidaResponseDTO::nota).thenComparingInt(JogadorPartidaResponseDTO::gols)).orElseThrow(), nomesPorCartao(jogadores, false), nomesPorCartao(jogadores, true));
    }
    private List<Jogador> titulares(EscalacaoEntity e) { return e.getJogadores().stream().filter(j -> j.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR).map(EscalacaoJogadorEntity::getJogador).toList(); }
    private void distribuirGols(List<Jogador> jogadores, int gols, Map<Jogador, int[]> eventos) { Random r = new Random(); for (int i = 0; i < gols; i++) eventos.get(jogadores.get(r.nextInt(jogadores.size())))[0]++; }
    private List<String> nomesPorGols(List<JogadorPartidaResponseDTO> jogadores, List<Jogador> elenco) { return jogadores.stream().filter(j -> elenco.stream().anyMatch(e -> e.getId().equals(j.jogadorId()))).flatMap(j -> java.util.stream.Stream.generate(j::nome).limit(j.gols())).toList(); }
    private List<String> nomesPorCartao(List<JogadorPartidaResponseDTO> jogadores, boolean vermelho) { return jogadores.stream().flatMap(j -> java.util.stream.Stream.generate(j::nome).limit(vermelho ? j.cartoesVermelhos() : j.cartoesAmarelos())).toList(); }
    private void salvarEstatisticas(PartidaSimulavel partida, DetalhesPartida detalhes) {
        boolean mataMata = partida instanceof PartidaMataMataEntity;
        List<EstatisticaJogadorPartidaEntity> estatisticas = detalhes.jogadores().stream()
                .map(jogador -> {
                    EstatisticaJogadorPartidaEntity estatistica =
                            new EstatisticaJogadorPartidaEntity();
                    estatistica.setPartidaId(partida.getId());
                    estatistica.setPartidaMataMata(mataMata);
                    estatistica.setJogadorId(jogador.jogadorId());
                    estatistica.setNomeJogador(jogador.nome());
                    estatistica.setNota(jogador.nota());
                    estatistica.setGols(jogador.gols());
                    estatistica.setCartoesAmarelos(jogador.cartoesAmarelos());
                    estatistica.setCartoesVermelhos(jogador.cartoesVermelhos());
                    return estatistica;
                })
                .toList();
        estatisticaBatchRepository.saveAll(estatisticas);
    }
    private record DetalhesPartida(List<String> golsMandante, List<String> golsVisitante, List<JogadorPartidaResponseDTO> jogadores, JogadorPartidaResponseDTO melhorJogador, List<String> cartoesAmarelos, List<String> cartoesVermelhos) {}
    private EscalacaoEntity buscarOuGerarEscalacao(ClubeEntity clube, boolean estrita) {
        if (clube.getTecnico() != null) {
            Optional<EscalacaoEntity> existente = escalacaoRepository.findTopByClubeOrderByDataHoraDesc(clube);
            if (existente.isPresent()) {
                return existente.get();
            }
            if (estrita) {
                throw new NaoEncontradoException("Escalação não encontrada para clube: " + clube.getNome() + ", cadastre uma escalação para seguir");
            }
        }
        return gerarEscalacaoAutomatica(clube);
    }

    private EscalacaoEntity gerarEscalacaoAutomatica(ClubeEntity clube) {
        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setDataHora(LocalDateTime.now());
        escalacao.setFormacao("4-4-2");

        List<Jogador> jogadores = jogadorRepository.findByClube(clube);

        List<Jogador> goleiros = filtrarPorPosicao(jogadores, Collections.singletonList("GOLEIRO"), 1);
        List<Jogador> defensores = filtrarPorPosicao(jogadores, List.of("ZAGUEIRO", "LATERAL"), 4);
        List<Jogador> meioCampo = filtrarPorPosicao(jogadores, Collections.singletonList("MEIO_CAMPO"), 4);
        List<Jogador> atacantes = filtrarPorPosicao(jogadores, Collections.singletonList("ATACANTE"), 2);

        List<Jogador> titulares = new ArrayList<>();
        titulares.addAll(goleiros);
        titulares.addAll(defensores);
        titulares.addAll(meioCampo);
        titulares.addAll(atacantes);

        for (Jogador jogador : titulares) {
            EscalacaoJogadorEntity ej = new EscalacaoJogadorEntity();
            ej.setEscalacao(escalacao);
            ej.setJogador(jogador);
            ej.setTipo(EscalacaoJogadorEntity.TipoJogador.TITULAR);
            escalacao.getJogadores().add(ej);
        }

        List<Jogador> reservasPossiveis = jogadores.stream()
                .filter(j -> !titulares.contains(j))
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(6)
                .toList();

        for (Jogador jogador : reservasPossiveis) {
            EscalacaoJogadorEntity ej = new EscalacaoJogadorEntity();
            ej.setEscalacao(escalacao);
            ej.setJogador(jogador);
            ej.setTipo(EscalacaoJogadorEntity.TipoJogador.RESERVA);
            escalacao.getJogadores().add(ej);
        }

        return escalacao;
    }

    private List<Jogador> filtrarPorPosicao(List<Jogador> jogadores, List<String> posicoes, int limite) {
        return jogadores.stream()
                .filter(j -> posicoes.contains(j.getPosicao()))
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(limite)
                .toList();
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

        Random random = new Random();
        if (diff > 10) return random.nextInt(3, 6);
        if (diff > 5) return random.nextInt(2, 4);
        return random.nextInt(0, 2);
    }

    private PartidaEntity.Resultado determinarResultado(int golsMandante, int golsVisitante) {
        if (golsMandante > golsVisitante) return PartidaEntity.Resultado.VITORIA_MANDANTE;
        if (golsMandante < golsVisitante) return PartidaEntity.Resultado.VITORIA_VISITANTE;
        return PartidaEntity.Resultado.EMPATE;
    }

    private void atualizarTabela(
            EdicaoCampeonatoEntity edicao,
            ClubeEntity clube,
            int golsPro,
            int golsContra,
            PartidaEntity.Resultado resultado,
            boolean isMandante,
            Long grupo
    ) {
        CampeonatoEntity campeonato = edicao.getCampeonato();

        TabelaCampeonatoEntity tabela = tabelaCampeonato
                .findByEdicaoIdAndClubeId(edicao.getId(), clube.getId())
                .orElse(null);

        if (tabela == null) {
            tabela = new TabelaCampeonatoEntity();
            tabela.setEdicao(edicao);
            tabela.setClube(clube);
            tabela.setJogos(0);
            tabela.setPontos(0);
            tabela.setVitorias(0);
            tabela.setEmpates(0);
            tabela.setDerrotas(0);
            tabela.setGolsPro(0);
            tabela.setGolsContra(0);
            tabela.setSaldoGols(0);
        }

        tabela.setJogos(tabela.getJogos() + 1);
        tabela.setGolsPro(tabela.getGolsPro() + golsPro);
        tabela.setGolsContra(tabela.getGolsContra() + golsContra);
        tabela.setSaldoGols(tabela.getSaldoGols() + (golsPro - golsContra));

        Long grupoDefinido;

        if (MATA_MATA.equals(campeonato.getTipo())){
            GrupoEntity grupoClube = grupoRepository.findByClubes_IdAndEdicao_Id(
                    tabela.getClube().getId(),
                    edicao.getId()
            ).orElse(null);

            if (grupoClube != null) {
                grupoDefinido = grupoClube.getId();
            } else {
                throw new DadosInvalidosException(
                        "Não foi possível encontrar o grupo para o clube nesta partida (edição: "
                                + edicao.getId() + ")"
                );
            }
            tabela.setGrupo(grupoDefinido);
        }

        switch (resultado)
        {
            case VITORIA_MANDANTE -> {
                if (isMandante) {
                    tabela.setVitorias(tabela.getVitorias() + 1);
                    tabela.setPontos(tabela.getPontos() + 3);
                } else {
                    tabela.setDerrotas(tabela.getDerrotas() + 1);
                }
            }
            case VITORIA_VISITANTE -> {
                if (!isMandante) {
                    tabela.setVitorias(tabela.getVitorias() + 1);
                    tabela.setPontos(tabela.getPontos() + 3);
                } else {
                    tabela.setDerrotas(tabela.getDerrotas() + 1);
                }
            }
            case EMPATE -> {
                tabela.setEmpates(tabela.getEmpates() + 1);
                tabela.setPontos(tabela.getPontos() + 1);
            }
        }

        tabelaCampeonato.save(tabela);
    }

    private void definirCampeaoPelaClassificacao(EdicaoCampeonatoEntity edicao) {
        List<TabelaCampeonatoEntity> classificacao = tabelaCampeonato
                .findByEdicaoOrderByPontosDescSaldoGolsDescGolsProDesc(edicao);

        if (classificacao.isEmpty()) {
            return;
        }
        ClubeEntity campeao = classificacao.get(0).getClube();
        ClubeEntity vice = classificacao.size() > 1 ? classificacao.get(1).getClube() : null;
        encerrarEdicao(edicao, campeao, vice);
    }

    private void definirCampeaoPelaFinal(EdicaoCampeonatoEntity edicao) {
        List<PartidaMataMataEntity> partidasDaFinal = partidaMataMataRepository
                .findByEdicaoAndFase(edicao, PartidaMataMataEntity.FaseMataMata.FINAL);

        if (partidasDaFinal.isEmpty() || partidasDaFinal.stream().anyMatch(partida -> !partida.isFinalizada())) {
            return;
        }
        ConfrontoMataMataService.ResultadoConfronto decisao = confrontoMataMataService.resolver(partidasDaFinal);
        encerrarEdicao(edicao, decisao.vencedor(), decisao.perdedor());
    }

    private void encerrarEdicao(EdicaoCampeonatoEntity edicao, ClubeEntity campeao, ClubeEntity vice) {
        edicao.setCampeao(campeao);
        edicao.setVice(vice);
        edicao.setEmAndamento(false);
        edicaoRepository.save(edicao);
        premiacaoService.premiar(edicao.getCampeonato(), campeao, vice);
    }

    private boolean isUltimaRodada(RodadaEntity rodada, EdicaoCampeonatoEntity edicao) {
        int totalRodadas = edicao.getRodadas().size();
        return rodada.getNumero() == totalRodadas;
    }

    private void cobrarSalariosSeMes(EdicaoCampeonatoEntity edicao, RodadaEntity rodada) {
        if (rodada.getNumero() <= 0 || rodada.getNumero() % financeiroProperties.getRodadasPorCiclo() != 0) {
            return;
        }
        for (ClubeParticipanteEntity participante : clubeParticipanteRepository.findByEdicao(edicao)) {
            receitaInstitucionalService.creditar(participante.getClube());
            salarioService.cobrarSalarios(participante.getClube());
        }
    }

}
