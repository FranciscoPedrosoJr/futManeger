package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RegraGoleadaSofrida implements RegraDemissao {

    private final DiretoriaProperties props;

    public RegraGoleadaSofrida(DiretoriaProperties props) {
        this.props = props;
    }

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        PartidaFinalizadaEvent p = ctx.partida();
        if (p == null) {
            return List.of();
        }
        boolean mandante = clube.getId().equals(p.mandanteId());
        int golsPro = mandante ? p.golsMandante() : p.golsVisitante();
        int golsContra = mandante ? p.golsVisitante() : p.golsMandante();
        if (golsContra - golsPro < props.getDiferencaGoleada()) {
            return List.of();
        }
        return List.of(new ImpactoConfianca(props.getImpactoGoleada(), "GOLEADA_SOFRIDA",
                "Derrota por " + golsContra + " a " + golsPro,
                "GOLEADA:" + (p.mataMata() ? "M" : "N") + p.partidaId()));
    }
}