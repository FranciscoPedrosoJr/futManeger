package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMensagemDiretoria;
import com.futmaneger.infrastructure.persistence.jpa.MensagemDiretoriaRepository;
import java.text.NumberFormat;
import java.math.BigDecimal;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class MensagemDiretoriaListener {

    private final MensagemDiretoriaRepository repository;

    public MensagemDiretoriaListener(MensagemDiretoriaRepository repository) {
        this.repository = repository;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoDemitir(TecnicoDemitidoEvent e) {
        MensagemDiretoriaEntity msg = new MensagemDiretoriaEntity();
        msg.setTecnicoId(e.tecnicoId());
        msg.setClubeId(e.clubeId());
        msg.setTemporadaId(e.temporadaId());
        msg.setTipo(TipoMensagemDiretoria.DEMISSAO);
        msg.setTitulo("Seu vínculo com o " + e.clubeNome() + " foi encerrado");
        msg.setTexto("Diretoria do " + e.clubeNome() + ": diante da dívida de " + moeda(e.divida())
                + ", acima do limite de " + moeda(e.limiteDivida()) + ", decidimos encerrar seu vínculo.");
        msg.setDivida(e.divida());
        msg.setLimiteDivida(e.limiteDivida());
        repository.save(msg);
    }

    private String moeda(BigDecimal v) {
        return NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(v);
    }
}