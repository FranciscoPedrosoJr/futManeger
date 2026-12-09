package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.application.dto.EscalacaoDisponibilidadeResponseDTO;
import com.futmaneger.application.dto.EscalacaoRequestDTO;
import com.futmaneger.application.dto.EscalacaoResponseDTO;
import com.futmaneger.application.dto.JogadorEscaladoDTO;
import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoJogadorRepository;
import com.futmaneger.infrastructure.persistence.jpa.EscalacaoRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EscalacaoUseCase {
    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final JogadorJpaRepository jogadorRepository;
    private final EscalacaoRepository escalacaoRepository;
    private final EscalacaoJogadorRepository escalacaoJogadorRepository;

    public EscalacaoUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            JogadorJpaRepository jogadorRepository,
            EscalacaoRepository escalacaoRepository,
            EscalacaoJogadorRepository escalacaoJogadorRepository
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.jogadorRepository = jogadorRepository;
        this.escalacaoRepository = escalacaoRepository;
        this.escalacaoJogadorRepository = escalacaoJogadorRepository;
    }

    @Transactional
    public EscalacaoResponseDTO escalar(EscalacaoRequestDTO request) {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        List<Long> titularesIds = validarIds(request.titulares(), "titulares");
        List<Long> reservasIds = validarIds(request.reservas(), "reservas");
        FormacaoTatica formacao = validarFormacao(request.formacao());
        validarQuantidades(titularesIds, reservasIds);
        List<Long> jogadoresIds = juntarIds(titularesIds, reservasIds);
        validarDuplicados(jogadoresIds);

        List<Jogador> jogadores = jogadorRepository.findAllById(jogadoresIds);
        validarJogadoresEncontrados(jogadoresIds, jogadores);
        validarPropriedade(clube, jogadores);

        Map<Long, Jogador> jogadoresPorId = jogadores.stream()
                .collect(Collectors.toMap(Jogador::getId, Function.identity()));
        List<Jogador> titulares = ordenarJogadores(titularesIds, jogadoresPorId);
        List<Jogador> reservas = ordenarJogadores(reservasIds, jogadoresPorId);
        validarComposicao(formacao, titulares);
        EscalacaoEntity escalacao = salvarEscalacao(clube, formacao.getDescricao());
        salvarJogadores(escalacao, titulares, reservas);

        return new EscalacaoResponseDTO(
                clube.getNome(),
                formacao.getDescricao(),
                mapearJogadores(titulares),
                mapearJogadores(reservas)
        );
    }

    private List<Long> validarIds(List<Long> ids, String campo) {
        if (ids == null || ids.stream().anyMatch(Objects::isNull)) {
            throw new DadosInvalidosException("A lista de " + campo + " contém um ID inválido");
        }
        return ids;
    }

    @Transactional(readOnly = true)
    public EscalacaoDisponibilidadeResponseDTO consultarDisponibilidade() {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        List<Jogador> elenco = jogadorRepository.findByClube(clube);
        Map<SetorTatico, Long> porSetor = elenco.stream()
                .collect(Collectors.groupingBy(
                        jogador -> SetorTatico.de(jogador.getPosicao()),
                        Collectors.counting()));
        int total = elenco.size();
        int minimo = FormacaoTatica.TOTAL_TITULARES + FormacaoTatica.TOTAL_RESERVAS;

        List<EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade> formacoes = new ArrayList<>();
        for (FormacaoTatica formacao : FormacaoTatica.values()) {
            int goleiros = faltam(formacao.getGoleiros(), porSetor, SetorTatico.GOLEIRO);
            int defensores = faltam(formacao.getDefensores(), porSetor, SetorTatico.DEFENSOR);
            int meias = faltam(formacao.getMeioCampistas(), porSetor, SetorTatico.MEIO_CAMPO);
            int atacantes = faltam(formacao.getAtacantes(), porSetor, SetorTatico.ATACANTE);
            int faltamSetores = goleiros + defensores + meias + atacantes;
            int reservas = Math.max(0, minimo - (total + faltamSetores));
            formacoes.add(new EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade(
                    formacao.getDescricao(),
                    faltamSetores + reservas == 0,
                    goleiros, defensores, meias, atacantes, reservas));
        }

        EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade recomendada = formacoes.stream()
                .min(Comparator.comparingInt(this::totalFaltante))
                .orElseThrow();
        boolean escalavel = recomendada.viavel();
        return new EscalacaoDisponibilidadeResponseDTO(
                escalavel ? EscalacaoDisponibilidadeResponseDTO.ESCALAVEL
                        : EscalacaoDisponibilidadeResponseDTO.BUSCAR_REFORCOS,
                total,
                minimo,
                new EscalacaoDisponibilidadeResponseDTO.ElencoPorSetor(
                        porSetor.getOrDefault(SetorTatico.GOLEIRO, 0L).intValue(),
                        porSetor.getOrDefault(SetorTatico.DEFENSOR, 0L).intValue(),
                        porSetor.getOrDefault(SetorTatico.MEIO_CAMPO, 0L).intValue(),
                        porSetor.getOrDefault(SetorTatico.ATACANTE, 0L).intValue()),
                recomendada.formacao(),
                formacoes);
    }

    private int faltam(int exigido, Map<SetorTatico, Long> porSetor, SetorTatico setor) {
        return (int) Math.max(0, exigido - porSetor.getOrDefault(setor, 0L));
    }

    private int totalFaltante(EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade formacao) {
        return formacao.faltamGoleiros() + formacao.faltamDefensores()
                + formacao.faltamMeioCampistas() + formacao.faltamAtacantes() + formacao.faltamReservas();
    }

    private FormacaoTatica validarFormacao(String formacao) {
        return FormacaoTatica.de(formacao).orElseThrow(() -> new DadosInvalidosException(
                "Formação inválida. Formações permitidas: " + FormacaoTatica.descricoesPermitidas()));
    }

    private void validarQuantidades(List<Long> titulares, List<Long> reservas) {
        if (titulares.size() != FormacaoTatica.TOTAL_TITULARES) {
            throw new DadosInvalidosException(
                    "A escalação deve ter exatamente " + FormacaoTatica.TOTAL_TITULARES + " titulares");
        }
        if (reservas.size() != FormacaoTatica.TOTAL_RESERVAS) {
            throw new DadosInvalidosException(
                    "A escalação deve ter exatamente " + FormacaoTatica.TOTAL_RESERVAS + " reservas");
        }
    }

    private void validarComposicao(FormacaoTatica formacao, List<Jogador> titulares) {
        Map<SetorTatico, Long> porSetor = titulares.stream()
                .collect(Collectors.groupingBy(
                        jogador -> SetorTatico.de(jogador.getPosicao()),
                        Collectors.counting()));
        if (porSetor.containsKey(SetorTatico.DESCONHECIDO)) {
            throw new DadosInvalidosException(
                    "Há titular com posição não reconhecida. Posições aceitas: GOLEIRO, ZAGUEIRO, LATERAL, MEIO_CAMPO, ATACANTE");
        }
        if (porSetor.getOrDefault(SetorTatico.GOLEIRO, 0L) < 1) {
            throw new DadosInvalidosException("A escalação precisa de um goleiro titular");
        }
        exigirSetor(porSetor, SetorTatico.GOLEIRO, formacao.getGoleiros(), formacao);
        exigirSetor(porSetor, SetorTatico.DEFENSOR, formacao.getDefensores(), formacao);
        exigirSetor(porSetor, SetorTatico.MEIO_CAMPO, formacao.getMeioCampistas(), formacao);
        exigirSetor(porSetor, SetorTatico.ATACANTE, formacao.getAtacantes(), formacao);
    }

    private void exigirSetor(
            Map<SetorTatico, Long> porSetor,
            SetorTatico setor,
            int esperado,
            FormacaoTatica formacao
    ) {
        long atual = porSetor.getOrDefault(setor, 0L);
        if (atual != esperado) {
            throw new DadosInvalidosException("A formação " + formacao.getDescricao() + " exige " + esperado
                    + " titular(es) no setor " + setor.name() + ", mas foram enviados " + atual);
        }
    }

    private List<Long> juntarIds(List<Long> titulares, List<Long> reservas) {
        List<Long> jogadoresIds = new ArrayList<>(titulares);
        jogadoresIds.addAll(reservas);
        return jogadoresIds;
    }

    private void validarDuplicados(List<Long> jogadoresIds) {
        if (new HashSet<>(jogadoresIds).size() != jogadoresIds.size()) {
            throw new DadosInvalidosException("Um jogador não pode aparecer mais de uma vez na escalação");
        }
    }

    private void validarJogadoresEncontrados(List<Long> jogadoresIds, List<Jogador> jogadores) {
        if (jogadores.size() != jogadoresIds.size()) {
            throw new NaoEncontradoException("Um ou mais jogadores da escalação não foram encontrados");
        }
    }

    private void validarPropriedade(ClubeEntity clube, List<Jogador> jogadores) {
        boolean possuiJogadorAdversario = jogadores.stream()
                .anyMatch(jogador -> jogador.getClube() == null
                        || !clube.getId().equals(jogador.getClube().getId()));
        if (possuiJogadorAdversario) {
            throw new AcessoNegadoException("A escalação só pode usar jogadores do clube autenticado");
        }
    }

    private List<Jogador> ordenarJogadores(List<Long> ids, Map<Long, Jogador> jogadoresPorId) {
        return ids.stream()
                .map(jogadoresPorId::get)
                .toList();
    }

    private EscalacaoEntity salvarEscalacao(ClubeEntity clube, String formacao) {
        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setFormacao(formacao);
        escalacao.setDataHora(LocalDateTime.now());
        return escalacaoRepository.save(escalacao);
    }

    private void salvarJogadores(
            EscalacaoEntity escalacao,
            List<Jogador> titulares,
            List<Jogador> reservas
    ) {
        List<EscalacaoJogadorEntity> jogadores = new ArrayList<>();
        for (Jogador jogador : titulares) {
            jogadores.add(criarVinculo(
                    escalacao,
                    jogador,
                    EscalacaoJogadorEntity.TipoJogador.TITULAR
            ));
        }
        for (Jogador jogador : reservas) {
            jogadores.add(criarVinculo(
                    escalacao,
                    jogador,
                    EscalacaoJogadorEntity.TipoJogador.RESERVA
            ));
        }
        escalacaoJogadorRepository.saveAll(jogadores);
    }

    private EscalacaoJogadorEntity criarVinculo(
            EscalacaoEntity escalacao,
            Jogador jogador,
            EscalacaoJogadorEntity.TipoJogador tipo
    ) {
        EscalacaoJogadorEntity vinculo = new EscalacaoJogadorEntity();
        vinculo.setEscalacao(escalacao);
        vinculo.setJogador(jogador);
        vinculo.setTipo(tipo);
        return vinculo;
    }

    private List<JogadorEscaladoDTO> mapearJogadores(List<Jogador> jogadores) {
        return jogadores.stream()
                .map(jogador -> new JogadorEscaladoDTO(jogador.getNome(), jogador.getPosicao()))
                .toList();
    }
}
