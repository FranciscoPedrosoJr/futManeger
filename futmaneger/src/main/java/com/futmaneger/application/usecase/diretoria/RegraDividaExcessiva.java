package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.config.FinanceiroProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

/** Avalia a divida nas rodadas em que os salarios sao cobrados, quando o saldo muda. */
@Component
public class RegraDividaExcessiva implements RegraDemissao {

    private final DiretoriaProperties props;
    private final FinanceiroProperties financeiroProps;

    public RegraDividaExcessiva(DiretoriaProperties props, FinanceiroProperties financeiroProps) {
        this.props = props;
        this.financeiroProps = financeiroProps;
    }

    @Override
    public List<ImpactoConfianca> avaliar(ClubeEntity clube, ContextoAvaliacao ctx) {
        int rodada = ctx.rodadaNumero();
        if (ctx.partida() != null || rodada <= 0 || rodada % financeiroProps.getRodadasPorCiclo() != 0) {
            return List.of();
        }
        Endividamento e = ctx.endividamento();
        int valor = switch (e.risco()) {
            case "ALTO" -> props.getImpactoDividaAlto();
            case "CRITICO" -> props.getImpactoDividaCritico();
            default -> 0;
        };
        if (valor == 0) {
            return List.of();
        }
        return List.of(new ImpactoConfianca(valor, "DIVIDA_" + e.risco(),
                "Divida de nivel " + e.risco() + " no fechamento da rodada " + rodada,
                "DIVIDA:T" + ctx.temporadaId() + ":R" + rodada));
    }
}