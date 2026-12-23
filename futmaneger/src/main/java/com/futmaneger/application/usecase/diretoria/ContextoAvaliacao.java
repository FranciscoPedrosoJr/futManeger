package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.ParticipanteEliminadoEvent;
import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.TemporadaFinalizadaEvent;
import java.util.function.Supplier;

/**
 * Dados do fato avaliado. Em avaliacao de rodada, {@code partida} e null. Em avaliacao de partida,
 * {@code rodadaNumero} e 0. O endividamento e calculado so quando alguma regra o consulta.
 */
public class ContextoAvaliacao {

    private final Long edicaoId;
    private final int rodadaNumero;
    private final Long temporadaId;
    private final PartidaFinalizadaEvent partida;
    private final EdicaoEncerradaEvent edicaoEncerrada;
    private final TemporadaFinalizadaEvent temporadaFinalizada;
    private final ParticipanteEliminadoEvent eliminado;
    private final Supplier<Endividamento> endividamentoSupplier;
    private Endividamento endividamento;

    public ContextoAvaliacao(Long edicaoId, int rodadaNumero, Long temporadaId, PartidaFinalizadaEvent partida,
                             EdicaoEncerradaEvent edicaoEncerrada, TemporadaFinalizadaEvent temporadaFinalizada, ParticipanteEliminadoEvent eliminado,
                             Supplier<Endividamento> endividamentoSupplier) {
        this.edicaoId = edicaoId;
        this.rodadaNumero = rodadaNumero;
        this.temporadaId = temporadaId;
        this.partida = partida;
        this.edicaoEncerrada = edicaoEncerrada;
        this.temporadaFinalizada = temporadaFinalizada;
        this.eliminado = eliminado;
        this.endividamentoSupplier = endividamentoSupplier;
    }

    public Long edicaoId() { return edicaoId; }
    public int rodadaNumero() { return rodadaNumero; }
    public Long temporadaId() { return temporadaId; }
    public PartidaFinalizadaEvent partida() { return partida; }
    public EdicaoEncerradaEvent edicaoEncerrada() { return edicaoEncerrada; }
    public TemporadaFinalizadaEvent temporadaFinalizada() { return temporadaFinalizada; }
    public ParticipanteEliminadoEvent eliminado() { return eliminado; }

    public Endividamento endividamento() {
        if (endividamento == null) {
            endividamento = endividamentoSupplier.get();
        }
        return endividamento;
    }
}