package com.futmaneger.application.usecase.escalacao;

import com.futmaneger.application.dto.EscalacaoDisponibilidadeResponseDTO;
import com.futmaneger.domain.entity.Jogador;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Calcula as formações que um elenco consegue montar. O mesmo resultado é
 * usado pela API de disponibilidade e pela geração automática.
 */
@Service
public class DisponibilidadeEscalacaoService {

    public EscalacaoDisponibilidadeResponseDTO analisar(List<Jogador> elenco) {
        Analise analise = calcular(elenco);
        AnaliseFormacao recomendada = analise.recomendada();
        return new EscalacaoDisponibilidadeResponseDTO(
                recomendada.viavel()
                        ? EscalacaoDisponibilidadeResponseDTO.ESCALAVEL
                        : EscalacaoDisponibilidadeResponseDTO.BUSCAR_REFORCOS,
                analise.totalJogadores(),
                analise.minimoJogadores(),
                new EscalacaoDisponibilidadeResponseDTO.ElencoPorSetor(
                        quantidade(analise.porSetor(), SetorTatico.GOLEIRO),
                        quantidade(analise.porSetor(), SetorTatico.DEFENSOR),
                        quantidade(analise.porSetor(), SetorTatico.MEIO_CAMPO),
                        quantidade(analise.porSetor(), SetorTatico.ATACANTE),
                        quantidade(analise.porSetor(), SetorTatico.DESCONHECIDO)),
                recomendada.formacao().getDescricao(),
                analise.formacoes().stream()
                        .map(AnaliseFormacao::paraResponse)
                        .toList());
    }

    /** Formação viável ou, se nenhuma for, a que exige menos reforços. */
    public FormacaoTatica recomendarFormacao(List<Jogador> elenco) {
        return calcular(elenco).recomendada().formacao();
    }

    public Optional<FormacaoTatica> encontrarFormacaoViavel(List<Jogador> elenco) {
        AnaliseFormacao recomendada = calcular(elenco).recomendada();
        return recomendada.viavel()
                ? Optional.of(recomendada.formacao())
                : Optional.empty();
    }

    private Analise calcular(List<Jogador> elenco) {
        Map<SetorTatico, Long> porSetor = elenco.stream()
                .collect(Collectors.groupingBy(
                        jogador -> SetorTatico.de(jogador.getPosicao()),
                        Collectors.counting()));
        int total = elenco.size();
        int minimo = FormacaoTatica.TOTAL_TITULARES + FormacaoTatica.TOTAL_RESERVAS;

        List<AnaliseFormacao> formacoes = java.util.Arrays.stream(FormacaoTatica.values())
                .map(formacao -> analisarFormacao(formacao, porSetor, total, minimo))
                .toList();
        AnaliseFormacao recomendada = formacoes.stream()
                .min(Comparator.comparingInt(AnaliseFormacao::totalFaltante))
                .orElseThrow();
        return new Analise(porSetor, total, minimo, formacoes, recomendada);
    }

    private AnaliseFormacao analisarFormacao(
            FormacaoTatica formacao,
            Map<SetorTatico, Long> porSetor,
            int total,
            int minimo
    ) {
        int goleiros = faltam(formacao.getGoleiros(), porSetor, SetorTatico.GOLEIRO);
        int defensores = faltam(formacao.getDefensores(), porSetor, SetorTatico.DEFENSOR);
        int meioCampistas = faltam(
                formacao.getMeioCampistas(), porSetor, SetorTatico.MEIO_CAMPO);
        int atacantes = faltam(formacao.getAtacantes(), porSetor, SetorTatico.ATACANTE);
        int faltamSetores = goleiros + defensores + meioCampistas + atacantes;
        int reservas = Math.max(0, minimo - (total + faltamSetores));
        return new AnaliseFormacao(
                formacao, goleiros, defensores, meioCampistas, atacantes, reservas);
    }

    private int faltam(int exigido, Map<SetorTatico, Long> porSetor, SetorTatico setor) {
        return (int) Math.max(0, exigido - porSetor.getOrDefault(setor, 0L));
    }

    private int quantidade(Map<SetorTatico, Long> porSetor, SetorTatico setor) {
        return porSetor.getOrDefault(setor, 0L).intValue();
    }

    private record Analise(
            Map<SetorTatico, Long> porSetor,
            int totalJogadores,
            int minimoJogadores,
            List<AnaliseFormacao> formacoes,
            AnaliseFormacao recomendada
    ) {
    }

    private record AnaliseFormacao(
            FormacaoTatica formacao,
            int faltamGoleiros,
            int faltamDefensores,
            int faltamMeioCampistas,
            int faltamAtacantes,
            int faltamReservas
    ) {
        private int totalFaltante() {
            return faltamGoleiros + faltamDefensores
                    + faltamMeioCampistas + faltamAtacantes + faltamReservas;
        }

        private boolean viavel() {
            return totalFaltante() == 0;
        }

        private EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade paraResponse() {
            return new EscalacaoDisponibilidadeResponseDTO.FormacaoDisponibilidade(
                    formacao.getDescricao(), viavel(), faltamGoleiros, faltamDefensores,
                    faltamMeioCampistas, faltamAtacantes, faltamReservas);
        }
    }
}
