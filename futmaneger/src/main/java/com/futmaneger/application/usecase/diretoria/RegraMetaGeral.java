package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RegraMetaGeral implements RegraDemissao {

    private final AvaliadorMetaGeralService avaliador;

    public RegraMetaGeral(AvaliadorMetaGeralService avaliador) {
        this.avaliador = avaliador;
    }

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        if (ctx.temporadaFinalizada() == null) {
            return List.of();
        }
        return avaliador.avaliar(clube, ctx.temporadaFinalizada());
    }
}