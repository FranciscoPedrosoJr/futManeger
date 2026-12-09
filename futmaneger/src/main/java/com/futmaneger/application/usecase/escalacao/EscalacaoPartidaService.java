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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Prepara e valida escalações usadas em partidas.
 */
@Service
public class EscalacaoPartidaService {
    private static final Logger LOG = LoggerFactory.getLogger(EscalacaoPartidaService.class);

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

    /**
     * Usa a escalação cadastrada. Em partidas estritas (do usuário), uma escalação inválida
     * é recusada para que o técnico cadastre outra. Nas demais, ela é substituída por uma
     * escalação automática, para que a temporada não pare por causa de outro clube.
     */
    public EscalacaoEntity obterParaPartida(
            EscalacaoEntity existente,
            ClubeEntity clube,
            boolean estrita
    ) {
        if (estrita) {
            return validar(existente, clube);
        }
        try {
            return validar(existente, clube);
        } catch (DadosInvalidosException exception) {
            LOG.warn("Escalação do clube {} substituída por uma automática: {}",
                    clube.getNome(), exception.getMessage());
            return gerarAutomatica(clube);
        }
    }

    /**
     * Monta a melhor escalação possível. Com um elenco que permite uma formação, o resultado
     * segue todas as regras. Sem isso, os titulares ausentes de um setor são completados
     * pelos melhores jogadores restantes, para que clubes controlados pelo sistema continuem
     * jogando. Abaixo de 11 jogadores não há time e a geração é recusada.
     */
    public EscalacaoEntity gerarAutomatica(ClubeEntity clube) {
        List<Jogador> jogadores = jogadorRepository.findByClube(clube);
        if (jogadores.size() < FormacaoTatica.TOTAL_TITULARES) {
            throw new DadosInvalidosException(
                    "Não foi possível gerar uma escalação automática para o clube "
                            + clube.getNome() + ": o elenco tem " + jogadores.size()
                            + " jogadores e são necessários pelo menos "
                            + FormacaoTatica.TOTAL_TITULARES + ". Busque reforços");
        }
        boolean formacaoViavel = disponibilidadeService
                .encontrarFormacaoViavel(jogadores).isPresent();
        FormacaoTatica formacao = disponibilidadeService.recomendarFormacao(jogadores);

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
        jogadores.stream()
                .filter(jogador -> !titulares.contains(jogador))
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(FormacaoTatica.TOTAL_TITULARES - titulares.size())
                .forEach(titulares::add);
        titulares.forEach(jogador -> adicionar(escalacao, jogador,
                EscalacaoJogadorEntity.TipoJogador.TITULAR));

        jogadores.stream()
                .filter(jogador -> !titulares.contains(jogador))
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(FormacaoTatica.TOTAL_RESERVAS)
                .forEach(jogador -> adicionar(escalacao, jogador,
                        EscalacaoJogadorEntity.TipoJogador.RESERVA));

        if (formacaoViavel) {
            try {
                validator.validarParaPartida(escalacao, clube);
            } catch (DadosInvalidosException exception) {
                throw new DadosInvalidosException(
                        "Não foi possível gerar uma escalação automática válida para o clube "
                                + clube.getNome() + ". " + exception.getMessage());
            }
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
