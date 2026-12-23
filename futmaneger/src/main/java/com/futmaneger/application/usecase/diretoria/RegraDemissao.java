package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;

public interface RegraDemissao {
    List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx);
}