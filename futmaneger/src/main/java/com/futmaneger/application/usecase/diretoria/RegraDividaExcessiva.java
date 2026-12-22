package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RegraDividaExcessiva implements RegraDemissao {

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        if (ctx.endividamento() == null || !ctx.endividamento().tecnicoPodeSerDemitido()) {
            return List.of();
        }
        return List.of(new ImpactoConfianca(
                0,
                "DIVIDA_EXCESSIVA",
                "Divida acima do limite permitido pela diretoria",
                "DIVIDA:" + ctx.edicaoId() + ":" + ctx.rodadaNumero(),
                true));
    }
}