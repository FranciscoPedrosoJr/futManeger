package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.entity.PosicaoJogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoEntity;
import com.futmaneger.infrastructure.persistence.entity.EscalacaoJogadorEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Mantém as invariantes da escalação em um único ponto, tanto no cadastro
 * quanto no momento em que uma partida usa uma escalação persistida.
 */
@Service
public class EscalacaoValidator {

    public void validarCabecalho(String formacaoInformada, int titulares, int reservas) {
        validarFormacao(formacaoInformada);
        validarQuantidades(titulares, reservas);
    }

    public FormacaoTatica validarNova(
            ClubeEntity clube,
            String formacaoInformada,
            List<Jogador> titulares,
            List<Jogador> reservas
    ) {
        FormacaoTatica formacao = validarFormacao(formacaoInformada);
        validarQuantidades(titulares == null ? -1 : titulares.size(),
                reservas == null ? -1 : reservas.size());
        validarJogadores(titulares, reservas);
        validarPropriedade(clube, juntar(titulares, reservas), true);
        validarComposicao(formacao, titulares);
        return formacao;
    }

    public void validarParaPartida(EscalacaoEntity escalacao, ClubeEntity clubeEsperado) {
        if (escalacao == null || escalacao.getClube() == null) {
            throw escalacaoDesatualizada("não possui clube associado");
        }
        if (clubeEsperado == null
                || !Objects.equals(escalacao.getClube().getId(), clubeEsperado.getId())) {
            throw escalacaoDesatualizada("não pertence ao clube da partida");
        }

        List<Jogador> titulares = new ArrayList<>();
        List<Jogador> reservas = new ArrayList<>();
        for (EscalacaoJogadorEntity vinculo : escalacao.getJogadores()) {
            if (vinculo == null || vinculo.getJogador() == null || vinculo.getTipo() == null) {
                throw escalacaoDesatualizada("contém vínculo de jogador inválido");
            }
            if (vinculo.getTipo() == EscalacaoJogadorEntity.TipoJogador.TITULAR) {
                titulares.add(vinculo.getJogador());
            } else if (vinculo.getTipo() == EscalacaoJogadorEntity.TipoJogador.RESERVA) {
                reservas.add(vinculo.getJogador());
            }
        }

        try {
            validarEstrutura(escalacao.getFormacao(), titulares, reservas);
            validarPropriedade(clubeEsperado, juntar(titulares, reservas), false);
        } catch (DadosInvalidosException exception) {
            throw escalacaoDesatualizada(exception.getMessage());
        }
    }

    private FormacaoTatica validarEstrutura(
            String formacaoInformada,
            List<Jogador> titulares,
            List<Jogador> reservas
    ) {
        FormacaoTatica formacao = validarFormacao(formacaoInformada);
        validarQuantidades(titulares == null ? -1 : titulares.size(),
                reservas == null ? -1 : reservas.size());
        validarJogadores(titulares, reservas);
        validarComposicao(formacao, titulares);
        return formacao;
    }

    private FormacaoTatica validarFormacao(String formacaoInformada) {
        return FormacaoTatica.de(formacaoInformada)
                .orElseThrow(() -> new DadosInvalidosException(
                        "Formação inválida. Formações permitidas: "
                                + FormacaoTatica.descricoesPermitidas()));
    }

    private void validarQuantidades(int titulares, int reservas) {
        if (titulares != FormacaoTatica.TOTAL_TITULARES) {
            throw new DadosInvalidosException(
                    "A escalação deve ter exatamente " + FormacaoTatica.TOTAL_TITULARES + " titulares");
        }
        if (reservas != FormacaoTatica.TOTAL_RESERVAS) {
            throw new DadosInvalidosException(
                    "A escalação deve ter exatamente " + FormacaoTatica.TOTAL_RESERVAS + " reservas");
        }
    }

    private void validarJogadores(List<Jogador> titulares, List<Jogador> reservas) {
        List<Jogador> todos = juntar(titulares, reservas);
        if (todos.stream().anyMatch(Objects::isNull)) {
            throw new DadosInvalidosException("A escalação contém jogador inválido");
        }
        Set<Long> ids = new HashSet<>();
        boolean possuiIdInvalidoOuRepetido = todos.stream()
                .map(Jogador::getId)
                .anyMatch(id -> id == null || !ids.add(id));
        if (possuiIdInvalidoOuRepetido) {
            throw new DadosInvalidosException("Um jogador não pode aparecer mais de uma vez na escalação");
        }
    }

    private void validarPropriedade(
            ClubeEntity clube,
            List<Jogador> jogadores,
            boolean acessoNegado
    ) {
        boolean possuiJogadorDeOutroClube = jogadores.stream()
                .anyMatch(jogador -> jogador.getClube() == null
                        || clube == null
                        || !Objects.equals(clube.getId(), jogador.getClube().getId()));
        if (!possuiJogadorDeOutroClube) {
            return;
        }
        if (acessoNegado) {
            throw new AcessoNegadoException(
                    "A escalação só pode usar jogadores do clube autenticado");
        }
        throw new DadosInvalidosException(
                "um ou mais jogadores não pertencem mais ao clube");
    }

    private void validarComposicao(FormacaoTatica formacao, List<Jogador> titulares) {
        Map<SetorTatico, Long> porSetor = titulares.stream()
                .collect(Collectors.groupingBy(
                        jogador -> SetorTatico.de(jogador.getPosicao()),
                        Collectors.counting()));
        if (porSetor.containsKey(SetorTatico.DESCONHECIDO)) {
            throw new DadosInvalidosException(
                    "Há titular com posição não reconhecida. Posições aceitas: "
                            + PosicaoJogador.nomesPermitidos());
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

    private List<Jogador> juntar(List<Jogador> titulares, List<Jogador> reservas) {
        List<Jogador> todos = new ArrayList<>(titulares == null ? List.of() : titulares);
        if (reservas != null) {
            todos.addAll(reservas);
        }
        return todos;
    }

    private DadosInvalidosException escalacaoDesatualizada(String motivo) {
        return new DadosInvalidosException(
                "Escalação inválida ou desatualizada: " + motivo
                        + ". Cadastre uma nova escalação ou busque reforços");
    }
}
