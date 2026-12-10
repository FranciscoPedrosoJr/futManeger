package com.futmaneger.calendario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.dto.AtualizarPeriodoCampeonatoRequestDTO;
import com.futmaneger.application.dto.AtualizarPeriodoCampeonatoResponseDTO;
import com.futmaneger.application.dto.AvancoTemporadaResponseDTO;
import com.futmaneger.application.dto.CriarCampeonatoRequestDTO;
import com.futmaneger.application.dto.CriarTemporadaRequestDTO;
import com.futmaneger.application.dto.EventoCalendarioResponseDTO;
import com.futmaneger.application.dto.GerarRodadasRequestDTO;
import com.futmaneger.application.dto.SituacaoAvanco;
import com.futmaneger.application.dto.TemporadaResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.calendario.AvancarTemporadaUseCase;
import com.futmaneger.application.usecase.calendario.ConsultarCalendarioUseCase;
import com.futmaneger.application.usecase.calendario.SimularPartidaDoUsuarioUseCase;
import com.futmaneger.application.usecase.campeonato.AtualizarPeriodoCampeonatoUseCase;
import com.futmaneger.application.usecase.campeonato.CriarCampeonatoUseCase;
import com.futmaneger.application.usecase.rodadas.GerarRodadasUseCase;
import com.futmaneger.application.usecase.temporada.AdicionarCampeonatoNaTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.BuscarTemporadasUseCase;
import com.futmaneger.application.usecase.temporada.CriarTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.FinalizarTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.IniciarTemporadaUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FormatoFase;
import com.futmaneger.infrastructure.persistence.entity.PartidaEntity;
import com.futmaneger.infrastructure.persistence.entity.RodadaEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.EstatisticaJogadorPartidaRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import com.futmaneger.infrastructure.persistence.jpa.RodadaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_calendario;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CalendarioTemporadaIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private TecnicoJpaRepository tecnicoRepository;
    @Autowired
    private JogadorRepository jogadorRepository;
    @Autowired
    private CampeonatoRepository campeonatoRepository;
    @Autowired
    private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired
    private EscalacaoRepository escalacaoRepository;
    @Autowired
    private EstatisticaJogadorPartidaRepository estatisticaJogadorPartidaRepository;
    @Autowired
    private FaseCampeonatoRepository faseRepository;
    @Autowired
    private PartidaRepository partidaRepository;
    @Autowired
    private RodadaRepository rodadaRepository;
    @Autowired
    private CriarCampeonatoUseCase criarCampeonato;
    @Autowired
    private AtualizarPeriodoCampeonatoUseCase atualizarPeriodo;
    @Autowired
    private BuscarTemporadasUseCase buscarTemporadas;
    @Autowired
    private CriarTemporadaUseCase criarTemporada;
    @Autowired
    private AdicionarCampeonatoNaTemporadaUseCase adicionarCampeonato;
    @Autowired
    private GerarRodadasUseCase gerarRodadas;
    @Autowired
    private IniciarTemporadaUseCase iniciarTemporada;
    @Autowired
    private ConsultarCalendarioUseCase consultarCalendario;
    @Autowired
    private AvancarTemporadaUseCase avancarTemporada;
    @Autowired
    private SimularPartidaDoUsuarioUseCase simularPartidaDoUsuario;
    @Autowired
    private FinalizarTemporadaUseCase finalizarTemporada;
    @Autowired
    private com.futmaneger.application.usecase.financeiro.ConsultarPainelFinanceiroUseCase painelFinanceiro;

    @AfterEach
    void limparSeguranca() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void temporadaAvancaAteAPartidaDoUsuarioERetomaAposFalha() {
        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setNome("Tecnico Teste");
        tecnico.setEmail("tecnico.calendario@teste.com");
        tecnico.setSenha("123456");
        tecnico = tecnicoRepository.save(tecnico);

        ClubeEntity usuario = criarClube("Clube Usuario");
        usuario.setTecnico(tecnico);
        usuario = clubeRepository.save(usuario);
        ClubeEntity b = criarClube("Clube B");
        ClubeEntity c = criarClube("Clube C");
        ClubeEntity d = criarClube("Clube D");
        criarElenco(usuario);
        criarElenco(b);
        criarElenco(c);
        criarElenco(d);

        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome("Liga do Calendario");
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);
        campeonato.setQuantidadeClubes(4);
        final Long campeonatoId = campeonatoRepository.save(campeonato).getId();

        TemporadaResponseDTO temporada = criarTemporada.executar(new CriarTemporadaRequestDTO(2026));
        Long temporadaId = temporada.id();

        TemporadaResponseDTO comCampeonato = adicionarCampeonato.executar(
                temporadaId, campeonatoId, List.of(usuario.getId(), b.getId(), c.getId(), d.getId()));
        Long edicaoId = comCampeonato.campeonatos().get(0).edicaoId();

        assertThatThrownBy(() -> iniciarTemporada.executar(temporadaId))
                .as("Não deve iniciar sem rodadas geradas")
                .isInstanceOf(DadosInvalidosException.class);

        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoId));

        List<PartidaEntity> partidasGeradas =
                partidaRepository.findByEdicao(edicaoRepository.findById(edicaoId).orElseThrow());
        assertThat(partidasGeradas).hasSize(12);
        assertThat(partidasGeradas)
                .as("Toda partida referencia a sua rodada")
                .allMatch(p -> p.getRodadaEntity() != null && p.getRodadaEntity().getNumero() == p.getRodada());

        List<RodadaEntity> rodadasGeradas = rodadaRepository.findByEdicaoIdAndFinalizadaFalseOrderByNumero(edicaoId);
        assertThat(rodadasGeradas).hasSize(6);
        rodadasGeradas.forEach(rodada ->
                assertThat(partidaRepository.findByRodadaEntity(rodada)).hasSize(2));

        TemporadaResponseDTO iniciada = iniciarTemporada.executar(temporadaId);
        assertThat(iniciada.estado()).isEqualTo("EM_ANDAMENTO");
        assertThat(iniciada.calendarioGerado()).isTrue();
        assertThat(iniciada.dataAtual()).isEqualTo(LocalDate.of(2026, 1, 1));

        assertThatThrownBy(() -> adicionarCampeonato.executar(temporadaId, campeonatoId, null))
                .as("Temporada iniciada não aceita novos campeonatos")
                .isInstanceOf(DadosInvalidosException.class);

        List<EventoCalendarioResponseDTO> calendario = consultarCalendario.listar(temporadaId, null);
        assertThat(calendario).hasSize(12);
        assertThat(calendario).allMatch(e -> e.status().equals("PENDENTE") && e.data() != null);
        assertDescansoMinimoEntreJogos(calendario);

        usuario.setPrecoIngresso(new java.math.BigDecimal("100"));
        usuario = clubeRepository.save(usuario);
        var projecao = painelFinanceiro.executar(usuario.getId(), 50, 12).projecao();
        assertThat(projecao.disponivel()).isTrue();
        assertThat(projecao.itens()).extracting(i -> i.categoria().name()).contains("COTA_TV", "PATROCINIO", "SALARIO");
        assertThat(projecao.itens()).filteredOn(i -> i.categoria().name().equals("SALARIO")).hasSize(1);
        assertThat(projecao.itens()).filteredOn(i -> i.categoria().name().equals("BILHETERIA")).hasSize(3);
        assertThat(projecao.saldoFinalProjetado()).isNotNull();

        long escalacoesAntesDoAvanco = escalacaoRepository.count();
        autenticarComo(tecnico.getEmail());

        AvancoTemporadaResponseDTO primeiroAvanco = avancarTemporada.executar(temporadaId);
        assertThat(primeiroAvanco.situacao()).isEqualTo(SituacaoAvanco.AGUARDANDO_USUARIO);
        assertThat(primeiroAvanco.proximoEvento().envolveClubeDoUsuario()).isTrue();

        Long eventoDoUsuario = primeiroAvanco.proximoEvento().id();

        assertThatThrownBy(() -> simularPartidaDoUsuario.executar(temporadaId, eventoDoUsuario))
                .as("Sem escalação cadastrada a partida do usuário falha")
                .isInstanceOf(NaoEncontradoException.class);

        EventoCalendarioResponseDTO comErro = consultarCalendario.proximo(temporadaId);
        assertThat(comErro.id()).isEqualTo(eventoDoUsuario);
        assertThat(comErro.status()).isEqualTo("ERRO");
        assertThat(comErro.mensagemErro()).isNotBlank();

        EscalacaoEntity legada = cadastrarEscalacaoLegada(usuario);
        assertThatThrownBy(() -> simularPartidaDoUsuario.executar(temporadaId, eventoDoUsuario))
                .as("Escalação persistida antes das novas regras também deve ser recusada")
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("inválida ou desatualizada")
                .hasMessageContaining("exatamente 11 titulares");
        escalacaoRepository.delete(legada);

        cadastrarEscalacao(usuario);

        int iteracoes = 0;
        AvancoTemporadaResponseDTO avanco = avancarTemporada.executar(temporadaId);
        while (avanco.situacao() == SituacaoAvanco.AGUARDANDO_USUARIO && iteracoes++ < 30) {
            simularPartidaDoUsuario.executar(temporadaId, avanco.proximoEvento().id());
            avanco = avancarTemporada.executar(temporadaId);
        }

        assertThat(avanco.situacao()).isEqualTo(SituacaoAvanco.SEM_PENDENCIAS);
        assertThat(avanco.podeFinalizar()).isTrue();
        assertThat(avanco.proximoEvento()).isNull();

        List<EventoCalendarioResponseDTO> aoFinal = consultarCalendario.listar(temporadaId, null);
        assertThat(aoFinal).allMatch(e -> e.status().equals("CONCLUIDO"));
        assertThat(aoFinal).allMatch(e -> e.golsMandante() != null && e.golsVisitante() != null);
        assertThat(edicaoRepository.findById(edicaoId).orElseThrow().getEmAndamento()).isFalse();
        assertThat(partidasGeradas).allSatisfy(partida ->
                assertThat(estatisticaJogadorPartidaRepository
                        .findByPartidaIdAndPartidaMataMata(partida.getId(), false))
                        .as("As estatísticas detalhadas da partida %s devem ser preservadas", partida.getId())
                        .isNotEmpty());
        assertThat(escalacaoRepository.count() - escalacoesAntesDoAvanco)
                .as("Somente a escalação cadastrada pelo usuário deve ser persistida")
                .isEqualTo(1);

        assertThat(avancarTemporada.executar(temporadaId).partidasSimuladas())
                .as("Avançar de novo não repete partidas concluídas")
                .isZero();

        TemporadaResponseDTO finalizada = finalizarTemporada.executar(temporadaId);
        assertThat(finalizada.estado()).isEqualTo("FINALIZADA");
        assertThat(painelFinanceiro.executar(usuario.getId(), 50, 12).resumoGeral().quantidade()).isPositive();
        assertThat(painelFinanceiro.executar(b.getId(), 50, 12).porCategoria())
                .extracting(x -> x.categoria().name()).contains("COTA_TV", "PATROCINIO", "SALARIO");

        assertThatThrownBy(() -> finalizarTemporada.executar(temporadaId))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void mataMataConfiguravelAgendaAsFasesSeguintesDuranteOAvanco() {
        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setNome("Tecnico Fora");
        tecnico.setEmail("tecnico.fora@teste.com");
        tecnico.setSenha("123456");
        tecnico = tecnicoRepository.save(tecnico);

        ClubeEntity clubeFora = criarClube("Clube Fora da Copa");
        clubeFora.setTecnico(tecnico);
        clubeRepository.save(clubeFora);

        List<ClubeEntity> participantes = new ArrayList<>();
        for (String nome : List.of("Copa A", "Copa B", "Copa C", "Copa D")) {
            ClubeEntity clube = criarClube(nome);
            criarElenco(clube);
            participantes.add(clube);
        }

        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Configuravel do Calendario");
        copa.setPais("Brasil");
        copa.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        copa.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        copa.setQuantidadeClubes(4);
        final CampeonatoEntity copaSalva = campeonatoRepository.save(copa);

        faseRepository.save(new FaseCampeonatoEntity(copaSalva, 1, "Semifinal", FormatoFase.JOGO_UNICO));
        faseRepository.save(new FaseCampeonatoEntity(copaSalva, 2, "Final", FormatoFase.IDA_E_VOLTA));

        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2027)).id();
        Long edicaoId = adicionarCampeonato.executar(
                        temporadaId, copaSalva.getId(),
                        participantes.stream().map(ClubeEntity::getId).toList())
                .campeonatos().get(0).edicaoId();

        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoId));
        iniciarTemporada.executar(temporadaId);

        assertThat(consultarCalendario.listar(temporadaId, null))
                .as("Só a primeira fase existe antes do avanço")
                .hasSize(2);

        autenticarComo(tecnico.getEmail());

        AvancoTemporadaResponseDTO avanco = avancarTemporada.executar(temporadaId);

        assertThat(avanco.situacao()).isEqualTo(SituacaoAvanco.SEM_PENDENCIAS);
        assertThat(avanco.partidasSimuladas()).isEqualTo(4);
        assertThat(avanco.podeFinalizar()).isTrue();

        List<EventoCalendarioResponseDTO> calendario = consultarCalendario.listar(temporadaId, null);
        assertThat(calendario).hasSize(4);
        assertThat(calendario).allMatch(e -> e.status().equals("CONCLUIDO"));
        assertDescansoMinimoEntreJogos(calendario);

        LocalDate ultimaSemifinal = calendario.stream().limit(2).map(EventoCalendarioResponseDTO::data)
                .max(LocalDate::compareTo).orElseThrow();
        LocalDate primeiraDaFinal = calendario.stream().skip(2).map(EventoCalendarioResponseDTO::data)
                .min(LocalDate::compareTo).orElseThrow();
        assertThat(primeiraDaFinal).isAfter(ultimaSemifinal);

        assertThat(edicaoRepository.findById(edicaoId).orElseThrow().getCampeao()).isNotNull();
        assertThat(finalizarTemporada.executar(temporadaId).estado()).isEqualTo("FINALIZADA");
    }

    @Test
    void competicaoSoJogaDentroDaSuaJanelaPrevista() {
        String emailUsuario = usuarioForaDaCompeticao("janela");
        List<ClubeEntity> clubes = criarClubesComElenco("Janela", 4);
        Long campeonatoId = criarCampeonatoPontosCorridos("Liga de Marco a Maio", 4, 3, 5);

        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2028)).id();
        TemporadaResponseDTO comCampeonato = adicionarCampeonato.executar(temporadaId, campeonatoId, idsDe(clubes));

        assertThat(comCampeonato.campeonatos().get(0).dataInicioPrevista()).isEqualTo(LocalDate.of(2028, 3, 1));
        assertThat(comCampeonato.campeonatos().get(0).dataFimPrevista()).isEqualTo(LocalDate.of(2028, 5, 31));

        gerarRodadas.executar(new GerarRodadasRequestDTO(comCampeonato.campeonatos().get(0).edicaoId()));
        TemporadaResponseDTO iniciada = iniciarTemporada.executar(temporadaId);
        assertThat(iniciada.dataAtual()).as("A data atual começa no início da temporada")
                .isEqualTo(LocalDate.of(2028, 1, 1));

        List<EventoCalendarioResponseDTO> calendario = consultarCalendario.listar(temporadaId, null);
        assertThat(calendario).hasSize(12);
        assertThat(calendario).allMatch(e ->
                !e.data().isBefore(LocalDate.of(2028, 3, 1)) && !e.data().isAfter(LocalDate.of(2028, 5, 31)));
        assertThat(calendario.get(0).data()).isEqualTo(LocalDate.of(2028, 3, 1));
        assertDescansoMinimoEntreJogos(calendario);

        autenticarComo(emailUsuario);
        AvancoTemporadaResponseDTO avanco = avancarTemporada.executar(temporadaId);

        LocalDate ultimaData = calendario.stream().map(EventoCalendarioResponseDTO::data)
                .max(LocalDate::compareTo).orElseThrow();
        assertThat(avanco.situacao()).isEqualTo(SituacaoAvanco.SEM_PENDENCIAS);
        assertThat(avanco.partidasSimuladas()).isEqualTo(12);
        assertThat(avanco.dataAtual()).as("O avanço leva a data atual até o último acontecimento")
                .isEqualTo(ultimaData);
    }

    @Test
    void naoIniciaQuandoAsPartidasNaoCabemNaJanelaDaCompeticao() {
        List<ClubeEntity> clubes = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            clubes.add(criarClube("Apertado " + i));
        }
        Long campeonatoId = criarCampeonatoPontosCorridos("Liga Apertada", 8, 3, 3);

        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2029)).id();
        Long edicaoId = adicionarCampeonato.executar(temporadaId, campeonatoId, idsDe(clubes))
                .campeonatos().get(0).edicaoId();
        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoId));

        assertThatThrownBy(() -> iniciarTemporada.executar(temporadaId))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("Liga Apertada")
                .hasMessageContaining("dentro do período previsto");

        assertThat(consultarCalendario.listar(temporadaId, null))
                .as("Nada fica agendado quando o início falha")
                .isEmpty();
    }

    @Test
    void duasCompeticoesComOsMesmosClubesNaoGeramConflitoDeDatas() {
        List<ClubeEntity> clubes = criarClubesComElenco("Concorrencia", 4);
        Long ligaA = criarCampeonatoPontosCorridos("Liga Concorrente A", 4, null, null);
        Long ligaB = criarCampeonatoPontosCorridos("Liga Concorrente B", 4, null, null);

        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2030)).id();
        adicionarCampeonato.executar(temporadaId, ligaA, idsDe(clubes));
        TemporadaResponseDTO comAmbas = adicionarCampeonato.executar(temporadaId, ligaB, idsDe(clubes));

        comAmbas.campeonatos().forEach(c ->
                gerarRodadas.executar(new GerarRodadasRequestDTO(c.edicaoId())));
        iniciarTemporada.executar(temporadaId);

        List<EventoCalendarioResponseDTO> calendario = consultarCalendario.listar(temporadaId, null);
        assertThat(calendario).hasSize(24);
        assertThat(calendario.stream().map(EventoCalendarioResponseDTO::campeonatoNome).distinct().toList())
                .containsExactlyInAnyOrder("Liga Concorrente A", "Liga Concorrente B");
        assertDescansoMinimoEntreJogos(calendario);
    }

    @Test
    void periodoDoCampeonatoPrecisaTerMesesCompletosEOrdenados() {
        assertThatThrownBy(() -> criarCampeonato.executar(requisicaoComPeriodo(5, 3)))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> criarCampeonato.executar(requisicaoComPeriodo(4, null)))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> criarCampeonato.executar(requisicaoComPeriodo(0, 13)))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void alterarOPeriodoAtualizaSoAsTemporadasQueAindaNaoComecaram() {
        List<ClubeEntity> clubes = criarClubesComElenco("Periodo Editavel", 4);
        Long campeonatoId = criarCampeonatoPontosCorridos("Liga de Periodo Editavel", 4, 3, 5);

        Long temporadaIniciada = criarTemporada.executar(new CriarTemporadaRequestDTO(2031)).id();
        TemporadaResponseDTO comCampeonato = adicionarCampeonato.executar(temporadaIniciada, campeonatoId, idsDe(clubes));
        gerarRodadas.executar(new GerarRodadasRequestDTO(comCampeonato.campeonatos().get(0).edicaoId()));
        iniciarTemporada.executar(temporadaIniciada);

        Long temporadaAguardando = criarTemporada.executar(new CriarTemporadaRequestDTO(2032)).id();
        adicionarCampeonato.executar(temporadaAguardando, campeonatoId, idsDe(clubes));

        AtualizarPeriodoCampeonatoResponseDTO resposta =
                atualizarPeriodo.executar(campeonatoId, new AtualizarPeriodoCampeonatoRequestDTO(6, 8));

        assertThat(resposta.mesInicio()).isEqualTo(6);
        assertThat(resposta.mesFim()).isEqualTo(8);
        assertThat(resposta.edicoesAtualizadas()).isEqualTo(1);
        assertThat(resposta.edicoesMantidas()).isEqualTo(1);
        assertThat(campeonatoRepository.findById(campeonatoId).orElseThrow().getMesInicio()).isEqualTo(6);

        var edicaoIniciada = buscarTemporadas.buscarPorId(temporadaIniciada).campeonatos().get(0);
        assertThat(edicaoIniciada.dataInicioPrevista())
                .as("Temporada iniciada mantém o período com que foi montada")
                .isEqualTo(LocalDate.of(2031, 3, 1));
        assertThat(edicaoIniciada.dataFimPrevista()).isEqualTo(LocalDate.of(2031, 5, 31));

        var edicaoAguardando = buscarTemporadas.buscarPorId(temporadaAguardando).campeonatos().get(0);
        assertThat(edicaoAguardando.dataInicioPrevista()).isEqualTo(LocalDate.of(2032, 6, 1));
        assertThat(edicaoAguardando.dataFimPrevista()).isEqualTo(LocalDate.of(2032, 8, 31));

        atualizarPeriodo.executar(campeonatoId, new AtualizarPeriodoCampeonatoRequestDTO(null, null));
        var semPeriodo = buscarTemporadas.buscarPorId(temporadaAguardando).campeonatos().get(0);
        assertThat(semPeriodo.dataInicioPrevista()).isNull();
        assertThat(semPeriodo.dataFimPrevista()).isNull();

        assertThatThrownBy(() -> atualizarPeriodo.executar(campeonatoId, new AtualizarPeriodoCampeonatoRequestDTO(8, 6)))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> atualizarPeriodo.executar(campeonatoId, new AtualizarPeriodoCampeonatoRequestDTO(5, null)))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> atualizarPeriodo.executar(999_999L, new AtualizarPeriodoCampeonatoRequestDTO(1, 2)))
                .isInstanceOf(NaoEncontradoException.class);
    }

    private CriarCampeonatoRequestDTO requisicaoComPeriodo(Integer mesInicio, Integer mesFim) {
        return new CriarCampeonatoRequestDTO("Periodo Invalido", "Brasil", null,
                AbrangenciaCampeonato.NACIONAL, null, null, mesInicio, mesFim, null);
    }

    private List<Long> idsDe(List<ClubeEntity> clubes) {
        return clubes.stream().map(ClubeEntity::getId).toList();
    }

    private List<ClubeEntity> criarClubesComElenco(String prefixo, int quantidade) {
        List<ClubeEntity> clubes = new ArrayList<>();
        for (int i = 1; i <= quantidade; i++) {
            ClubeEntity clube = criarClube(prefixo + " " + i);
            criarElenco(clube);
            clubes.add(clube);
        }
        return clubes;
    }

    private Long criarCampeonatoPontosCorridos(String nome, int quantidadeClubes, Integer mesInicio, Integer mesFim) {
        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome(nome);
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);
        campeonato.setQuantidadeClubes(quantidadeClubes);
        campeonato.setMesInicio(mesInicio);
        campeonato.setMesFim(mesFim);
        return campeonatoRepository.save(campeonato).getId();
    }

    private String usuarioForaDaCompeticao(String sufixo) {
        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setNome("Tecnico " + sufixo);
        tecnico.setEmail("tecnico." + sufixo + "@teste.com");
        tecnico.setSenha("123456");
        tecnico = tecnicoRepository.save(tecnico);

        ClubeEntity clube = criarClube("Clube do Usuario " + sufixo);
        clube.setTecnico(tecnico);
        clubeRepository.save(clube);
        return tecnico.getEmail();
    }

    private void assertDescansoMinimoEntreJogos(List<EventoCalendarioResponseDTO> calendario) {
        Map<Long, List<LocalDate>> datasPorClube = new HashMap<>();
        for (EventoCalendarioResponseDTO evento : calendario) {
            datasPorClube.computeIfAbsent(evento.mandanteId(), k -> new ArrayList<>()).add(evento.data());
            datasPorClube.computeIfAbsent(evento.visitanteId(), k -> new ArrayList<>()).add(evento.data());
        }
        datasPorClube.values().forEach(datas -> {
            Collections.sort(datas);
            for (int i = 1; i < datas.size(); i++) {
                long dias = java.time.temporal.ChronoUnit.DAYS.between(datas.get(i - 1), datas.get(i));
                assertThat(dias).as("Dois dias completos de descanso entre jogos do mesmo clube")
                        .isGreaterThanOrEqualTo(3);
            }
        });
    }

    private void autenticarComo(String email) {
        var usuario = new User(email, "", Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities()));
    }

    private ClubeEntity criarClube(String nome) {
        return clubeRepository.save(new ClubeEntity(nome, "SP", "Brasil"));
    }

    private void criarElenco(ClubeEntity clube) {
        String[] posicoes = {
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE",
                "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
        };
        for (int i = 0; i < posicoes.length; i++) {
            Jogador jogador = new Jogador(posicoes[i] + "-" + clube.getId(), posicoes[i], 60 + i, false, false, clube);
            jogador.setValorMercado(new java.math.BigDecimal("1000000"));
            jogadorRepository.save(jogador);
        }
    }

    private EscalacaoEntity cadastrarEscalacaoLegada(ClubeEntity clube) {
        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setDataHora(java.time.LocalDateTime.now());
        escalacao.setFormacao("4-4-2");

        EscalacaoJogadorEntity item = new EscalacaoJogadorEntity();
        item.setEscalacao(escalacao);
        item.setJogador(jogadorRepository.findByClube(clube).get(0));
        item.setTipo(EscalacaoJogadorEntity.TipoJogador.TITULAR);
        escalacao.getJogadores().add(item);
        return escalacaoRepository.save(escalacao);
    }

    private void cadastrarEscalacao(ClubeEntity clube) {
        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setDataHora(java.time.LocalDateTime.now());
        escalacao.setFormacao("4-4-2");

        List<Jogador> jogadores = jogadorRepository.findByClube(clube).stream()
                .sorted(java.util.Comparator.comparing(Jogador::getId))
                .toList();
        for (int i = 0; i < jogadores.size(); i++) {
            EscalacaoJogadorEntity item = new EscalacaoJogadorEntity();
            item.setEscalacao(escalacao);
            item.setJogador(jogadores.get(i));
            item.setTipo(i < 11
                    ? EscalacaoJogadorEntity.TipoJogador.TITULAR
                    : EscalacaoJogadorEntity.TipoJogador.RESERVA);
            escalacao.getJogadores().add(item);
        }
        escalacaoRepository.save(escalacao);
    }
}
