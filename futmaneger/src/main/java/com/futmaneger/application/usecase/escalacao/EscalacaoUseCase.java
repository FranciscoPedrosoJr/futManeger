package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.application.dto.EscalacaoDisponibilidadeResponseDTO;
import com.futmaneger.application.dto.EscalacaoRequestDTO;
import com.futmaneger.application.dto.EscalacaoResponseDTO;
import com.futmaneger.application.dto.JogadorEscaladoDTO;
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
    private final EscalacaoValidator validator;
    private final DisponibilidadeEscalacaoService disponibilidadeService;

    public EscalacaoUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            JogadorJpaRepository jogadorRepository,
            EscalacaoRepository escalacaoRepository,
            EscalacaoJogadorRepository escalacaoJogadorRepository,
            EscalacaoValidator validator,
            DisponibilidadeEscalacaoService disponibilidadeService
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.jogadorRepository = jogadorRepository;
        this.escalacaoRepository = escalacaoRepository;
        this.escalacaoJogadorRepository = escalacaoJogadorRepository;
        this.validator = validator;
        this.disponibilidadeService = disponibilidadeService;
    }

    @Transactional
    public EscalacaoResponseDTO escalar(EscalacaoRequestDTO request) {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        List<Long> titularesIds = validarIds(request.titulares(), "titulares");
        List<Long> reservasIds = validarIds(request.reservas(), "reservas");
        validator.validarCabecalho(request.formacao(), titularesIds.size(), reservasIds.size());
        List<Long> jogadoresIds = juntarIds(titularesIds, reservasIds);
        validarDuplicados(jogadoresIds);

        List<Jogador> jogadores = jogadorRepository.findAllById(jogadoresIds);
        validarJogadoresEncontrados(jogadoresIds, jogadores);

        Map<Long, Jogador> jogadoresPorId = jogadores.stream()
                .collect(Collectors.toMap(Jogador::getId, Function.identity()));
        List<Jogador> titulares = ordenarJogadores(titularesIds, jogadoresPorId);
        List<Jogador> reservas = ordenarJogadores(reservasIds, jogadoresPorId);
        FormacaoTatica formacao = validator.validarNova(
                clube, request.formacao(), titulares, reservas);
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
        return disponibilidadeService.analisar(jogadorRepository.findByClube(clube));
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
