package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.ConfiancaFaixaEvent;
import com.futmaneger.application.evento.MetaAvaliadaEvent;
import com.futmaneger.application.evento.MetaGeralAvaliadaEvent;
import com.futmaneger.application.evento.MetasGeradasEvent;
import com.futmaneger.application.evento.TecnicoDemitidoEvent;
import com.futmaneger.infrastructure.persistence.entity.FaixaConfianca;
import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMensagemDiretoria;
import com.futmaneger.infrastructure.persistence.jpa.MensagemDiretoriaRepository;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class MensagemDiretoriaListener {

    private final MensagemDiretoriaRepository repository;

    public MensagemDiretoriaListener(MensagemDiretoriaRepository repository) {
        this.repository = repository;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoDemitir(TecnicoDemitidoEvent e) {
        MensagemDiretoriaEntity msg = nova(e.tecnicoId(), e.clubeId(), e.temporadaId(), TipoMensagemDiretoria.DEMISSAO);
        msg.setTitulo("Seu vínculo com o " + e.clubeNome() + " foi encerrado");
        String causa = e.divida() != null
                ? "diante da dívida de " + moeda(e.divida()) + ", acima do limite de " + moeda(e.limiteDivida())
                : "diante dos resultados recentes e da perda de confiança da diretoria";
        msg.setTexto("Diretoria do " + e.clubeNome() + ": " + causa + ", decidimos encerrar seu vínculo.");
        msg.setDivida(e.divida());
        msg.setLimiteDivida(e.limiteDivida());
        msg.setConfianca(e.confianca());
        repository.save(msg);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoMudarFaixa(ConfiancaFaixaEvent e) {
        boolean ultimato = e.faixa() == FaixaConfianca.ULTIMATO;
        MensagemDiretoriaEntity msg = nova(e.tecnicoId(), e.clubeId(), e.temporadaId(),
                ultimato ? TipoMensagemDiretoria.ULTIMATO : TipoMensagemDiretoria.AVISO);
        msg.setTitulo(ultimato ? "Ultimato da diretoria do " + e.clubeNome() : "Aviso da diretoria do " + e.clubeNome());
        msg.setTexto(ultimato
                ? "Diretoria do " + e.clubeNome() + ": a confiança no seu trabalho caiu para " + e.confianca()
                        + ". Este é o último aviso. Sem reação imediata, encerraremos seu vínculo."
                : "Diretoria do " + e.clubeNome() + ": a confiança no seu trabalho caiu para " + e.confianca()
                        + ". Esperamos resultados melhores e finanças sob controle.");
        msg.setConfianca(e.confianca());
        repository.save(msg);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoGerarMetas(MetasGeradasEvent e) {
        MensagemDiretoriaEntity msg = nova(e.tecnicoId(), e.clubeId(), e.temporadaId(), TipoMensagemDiretoria.METAS_TEMPORADA);
        msg.setTitulo("Metas da diretoria do " + e.clubeNome());
        msg.setTexto("Diretoria do " + e.clubeNome() + ": estas são as metas para a temporada.\n- "
                + String.join("\n- ", e.linhas()));
        repository.save(msg);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoAvaliarMeta(MetaAvaliadaEvent e) {
        MensagemDiretoriaEntity msg = nova(e.tecnicoId(), e.clubeId(), e.temporadaId(),
                e.cumprida() ? TipoMensagemDiretoria.META_CUMPRIDA : TipoMensagemDiretoria.META_FALHOU);
        msg.setTitulo(e.cumprida() ? "Meta cumprida: " + e.campeonato() : "Meta não cumprida: " + e.campeonato());
        msg.setTexto("Diretoria do " + e.clubeNome() + ": a meta de " + e.alvo().getDescricao() + " no "
                + e.campeonato() + (e.cumprida() ? " foi cumprida. Parabéns." : " não foi cumprida."));
        repository.save(msg);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoAvaliarMetaGeral(MetaGeralAvaliadaEvent e) {
        MensagemDiretoriaEntity msg = nova(e.tecnicoId(), e.clubeId(), e.temporadaId(),
                e.cumprida() ? TipoMensagemDiretoria.META_CUMPRIDA : TipoMensagemDiretoria.META_FALHOU);
        msg.setTitulo(e.cumprida() ? "Meta geral cumprida" : "Meta geral não cumprida");
        msg.setTexto("Diretoria do " + e.clubeNome() + ": a meta geral da temporada, " + e.tipo().getDescricao()
                + (e.cumprida() ? ", foi cumprida." : ", não foi cumprida."));
        repository.save(msg);
    }

    private MensagemDiretoriaEntity nova(Long tecnicoId, Long clubeId, Long temporadaId, TipoMensagemDiretoria tipo) {
        MensagemDiretoriaEntity msg = new MensagemDiretoriaEntity();
        msg.setTecnicoId(tecnicoId);
        msg.setClubeId(clubeId);
        msg.setTemporadaId(temporadaId);
        msg.setTipo(tipo);
        return msg;
    }

    private String moeda(BigDecimal v) {
        return NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(v);
    }
}
