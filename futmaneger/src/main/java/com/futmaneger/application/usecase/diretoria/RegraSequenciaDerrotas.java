package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

/** Cada derrota que mantem ou amplia uma sequencia de pelo menos N derrotas gera impacto. */
@Component
public class RegraSequenciaDerrotas implements RegraDemissao {

    private final DiretoriaProperties props;
    private final HistoricoResultadosService resultados;

    public RegraSequenciaDerrotas(DiretoriaProperties props, HistoricoResultadosService resultados) {
        this.props = props;
        this.resultados = resultados;
    }

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        PartidaFinalizadaEvent p = ctx.partida();
        if (p == null) {
            return List.of();
        }
        int n = props.getDerrotasSeguidas();
        if (resultados.derrotasSeguidas(clube.getId(), n) < n) {
            return List.of();
        }
        return List.of(new ImpactoConfianca(props.getImpactoSequenciaDerrotas(), "SEQUENCIA_DERROTAS",
                n + " derrotas seguidas ou mais",
                "DERROTAS:" + (p.mataMata() ? "M" : "N") + p.partidaId()));
    }
}