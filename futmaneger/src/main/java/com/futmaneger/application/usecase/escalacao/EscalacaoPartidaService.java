package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Prepara e valida escalações usadas em partidas.
 */
@Service
public class EscalacaoPartidaService {
    private final JogadorRepository jogadorRepository;
    private final EscalacaoValidator validator;
    private final DisponibilidadeEscalacaoService disponibilidadeService;

    public EscalacaoPartidaService(
            JogadorRepository jogadorRepository,
            EscalacaoValidator validator,
            DisponibilidadeEscalacaoService disponibilidadeService
    ) {
        this.jogadorRepository = jogadorRepository;
        this.validator = validator;
        this.disponibilidadeService = disponibilidadeService;
    }

    public EscalacaoEntity validar(EscalacaoEntity escalacao, ClubeEntity clubeEsperado) {
        validator.validarParaPartida(escalacao, clubeEsperado);
        return escalacao;
    }

    public EscalacaoEntity gerarAutomatica(ClubeEntity clube) {
        List<Jogador> jogadores = jogadorRepository.findByClube(clube);
        FormacaoTatica formacao = disponibilidadeService.encontrarFormacaoViavel(jogadores)
                .orElseThrow(() -> new DadosInvalidosException(
                        "Não foi possível gerar uma escalação automática válida para o clube "
                                + clube.getNome() + ". Nenhuma formação é viável; busque reforços"));

        EscalacaoEntity escalacao = new EscalacaoEntity();
        escalacao.setClube(clube);
        escalacao.setDataHora(LocalDateTime.now());
        escalacao.setFormacao(formacao.getDescricao());

        List<Jogador> titulares = new ArrayList<>();
        titulares.addAll(selecionar(jogadores, SetorTatico.GOLEIRO, formacao.getGoleiros()));
        titulares.addAll(selecionar(jogadores, SetorTatico.DEFENSOR, formacao.getDefensores()));
        titulares.addAll(selecionar(
                jogadores, SetorTatico.MEIO_CAMPO, formacao.getMeioCampistas()));
        titulares.addAll(selecionar(jogadores, SetorTatico.ATACANTE, formacao.getAtacantes()));
        titulares.forEach(jogador -> adicionar(escalacao, jogador,
                EscalacaoJogadorEntity.TipoJogador.TITULAR));

        jogadores.stream()
                .filter(jogador -> !titulares.contains(jogador))
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(FormacaoTatica.TOTAL_RESERVAS)
                .forEach(jogador -> adicionar(escalacao, jogador,
                        EscalacaoJogadorEntity.TipoJogador.RESERVA));

        try {
            validator.validarParaPartida(escalacao, clube);
        } catch (DadosInvalidosException exception) {
            throw new DadosInvalidosException(
                    "Não foi possível gerar uma escalação automática válida para o clube "
                            + clube.getNome() + ". " + exception.getMessage());
        }
        return escalacao;
    }

    private List<Jogador> selecionar(
            List<Jogador> jogadores,
            SetorTatico setor,
            int limite
    ) {
        return jogadores.stream()
                .filter(jogador -> SetorTatico.de(jogador.getPosicao()) == setor)
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(limite)
                .toList();
    }

    private void adicionar(
            EscalacaoEntity escalacao,
            Jogador jogador,
            EscalacaoJogadorEntity.TipoJogador tipo
    ) {
        EscalacaoJogadorEntity vinculo = new EscalacaoJogadorEntity();
        vinculo.setEscalacao(escalacao);
        vinculo.setJogador(jogador);
        vinculo.setTipo(tipo);
        escalacao.getJogadores().add(vinculo);
    }
}
