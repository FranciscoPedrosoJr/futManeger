package com.futmaneger.application.usecase.financeiro;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.config.FinanceiroProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;

/** Calculo de endividamento compartilhado pelo painel financeiro e pela diretoria. */
@Service
public class EndividamentoService {

    private final FinanceiroProperties props;
    private final JogadorRepository jogadorRepository;
    private final ReceitaInstitucionalService receitaService;

    public EndividamentoService(FinanceiroProperties props, JogadorRepository jogadorRepository,
                                ReceitaInstitucionalService receitaService) {
        this.props = props;
        this.jogadorRepository = jogadorRepository;
        this.receitaService = receitaService;
    }

    public Endividamento calcular(ClubeEntity clube) {
        List<Jogador> jogadores = jogadorRepository.findByClube(clube);
        return calcular(clube, clube.getSaldo(), receitaService.valorElenco(jogadores));
    }

    public Endividamento calcular(ClubeEntity clube, BigDecimal saldoClube, BigDecimal valorElenco) {
        BigDecimal saldo = saldoClube == null ? BigDecimal.ZERO : saldoClube;
        BigDecimal divida = saldo.signum() < 0 ? saldo.negate() : BigDecimal.ZERO;
        BigDecimal limite = valorElenco.multiply(props.getLimiteDividaSobreElenco()).setScale(0, RoundingMode.HALF_UP);
        BigDecimal margem = limite.subtract(divida);
        double pct = limite.signum() > 0
                ? divida.multiply(BigDecimal.valueOf(100)).divide(limite, 2, RoundingMode.HALF_UP).doubleValue()
                : (divida.signum() > 0 ? 100.0 : 0.0);
        String risco;
        if (divida.signum() == 0) {
            risco = "SEM_DIVIDA";
        } else if (pct < 25) {
            risco = "BAIXO";
        } else if (pct < 50) {
            risco = "MEDIO";
        } else if (pct < 80) {
            risco = "ALTO";
        } else {
            risco = "CRITICO";
        }
        boolean demissivel = clube.getTecnico() != null && divida.compareTo(limite) > 0;
        return new Endividamento(divida, limite, margem, pct, risco, demissivel);
    }
}