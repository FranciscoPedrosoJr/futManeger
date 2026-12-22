package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

/** Converte a avaliacao das metas, feita no encerramento da edicao, em impactos de confianca. */
@Component
public class RegraMetaCampeonato implements RegraDemissao {

    private final AvaliadorMetasService avaliadorMetas;

    public RegraMetaCampeonato(AvaliadorMetasService avaliadorMetas) {
        this.avaliadorMetas = avaliadorMetas;
    }

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        if (ctx.edicaoEncerrada() == null) {
            return List.of();
        }
        return avaliadorMetas.avaliar(clube, ctx.edicaoEncerrada());
    }
}
