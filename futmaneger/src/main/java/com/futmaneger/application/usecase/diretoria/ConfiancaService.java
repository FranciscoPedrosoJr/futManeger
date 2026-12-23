package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.evento.ConfiancaFaixaEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ConfiancaTecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaixaConfianca;
import com.futmaneger.infrastructure.persistence.entity.HistoricoConfiancaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ConfiancaTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoConfiancaRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Mantem o medidor de confianca do par tecnico/clube e o historico de variacoes. */
@Service
public class ConfiancaService {

    public static final int MAXIMO = 100;

    /** Confianca depois da aplicacao e os impactos efetivamente registrados (sem os repetidos). */
    public record Resultado(int valor, List<ImpactoConfianca> aplicados) { }

    private final ConfiancaTecnicoRepository confiancaRepository;
    private final HistoricoConfiancaRepository historicoRepository;
    private final DiretoriaProperties props;
    private final ApplicationEventPublisher publisher;

    public ConfiancaService(ConfiancaTecnicoRepository confiancaRepository,
                            HistoricoConfiancaRepository historicoRepository,
                            DiretoriaProperties props, ApplicationEventPublisher publisher) {
        this.confiancaRepository = confiancaRepository;
        this.historicoRepository = historicoRepository;
        this.props = props;
        this.publisher = publisher;
    }

    /** Novo vinculo comeca do valor inicial, descartando o que existia para o mesmo par. */
    @EventListener
    @Transactional
    public void aoVincular(TecnicoVinculadoEvent evento) {
        historicoRepository.deleteByTecnicoIdAndClubeId(evento.tecnicoId(), evento.clubeId());
        confiancaRepository.deleteByTecnicoIdAndClubeId(evento.tecnicoId(), evento.clubeId());
        confiancaRepository.flush();
        criar(evento.tecnicoId(), evento.clubeId());
    }

    public void registrarJogo(Long tecnicoId, Long clubeId) {
        ConfiancaTecnicoEntity c = obterOuCriar(tecnicoId, clubeId);
        c.setJogosDesdeVinculo(c.getJogosDesdeVinculo() + 1);
        confiancaRepository.save(c);
    }

    // Sem @Transactional proprio: roda na transacao do avaliador, que isola falhas de logica sem marcar rollback.
    public Resultado aplicar(ClubeEntity clube, Long temporadaId, List<ImpactoConfianca> impactos) {
        Long tecnicoId = clube.getTecnico().getId();
        ConfiancaTecnicoEntity c = obterOuCriar(tecnicoId, clube.getId());
        boolean emCarencia = c.getJogosDesdeVinculo() <= props.getCarenciaJogos();
        int valor = c.getValor();
        List<ImpactoConfianca> aplicados = new ArrayList<>();
        for (ImpactoConfianca i : impactos) {
            if (historicoRepository.existsByTecnicoIdAndClubeIdAndChaveOrigem(tecnicoId, clube.getId(), i.chaveOrigem())) {
                continue;
            }
            int novo = Math.max(0, Math.min(MAXIMO, valor + i.valor()));
            if (emCarencia && i.valor() < 0) {
                novo = Math.max(novo, Math.min(valor, props.getPisoCarencia()));
            }
            valor = novo;
            HistoricoConfiancaEntity h = new HistoricoConfiancaEntity();
            h.setTecnicoId(tecnicoId);
            h.setClubeId(clube.getId());
            h.setImpacto(i.valor());
            h.setConfiancaResultante(valor);
            h.setMotivo(i.motivo());
            h.setDescricao(i.descricao());
            h.setChaveOrigem(i.chaveOrigem());
            historicoRepository.save(h);
            aplicados.add(i);
        }
        c.setValor(valor);
        c.setAtualizadaEm(LocalDateTime.now());
        FaixaConfianca faixa = faixaDe(valor);
        boolean piorou = faixa.compareTo(c.getFaixaNotificada()) > 0;
        c.setFaixaNotificada(faixa);
        confiancaRepository.save(c);
        // Zero e demissao; avisos so valem enquanto o tecnico segue no cargo.
        if (piorou && valor > 0) {
            publisher.publishEvent(new ConfiancaFaixaEvent(tecnicoId, clube.getId(), clube.getNome(),
                    temporadaId, faixa, valor));
        }
        return new Resultado(valor, aplicados);
    }

    public FaixaConfianca faixaDe(int valor) {
        if (valor < props.getLimiteUltimato()) {
            return FaixaConfianca.ULTIMATO;
        }
        if (valor < props.getLimiteAviso()) {
            return FaixaConfianca.AVISO;
        }
        return FaixaConfianca.NORMAL;
    }

    private ConfiancaTecnicoEntity obterOuCriar(Long tecnicoId, Long clubeId) {
        return confiancaRepository.findByTecnicoIdAndClubeId(tecnicoId, clubeId)
                .orElseGet(() -> criar(tecnicoId, clubeId));
    }

    private ConfiancaTecnicoEntity criar(Long tecnicoId, Long clubeId) {
        ConfiancaTecnicoEntity c = new ConfiancaTecnicoEntity();
        c.setTecnicoId(tecnicoId);
        c.setClubeId(clubeId);
        c.setValor(props.getConfiancaInicial());
        c.setFaixaNotificada(faixaDe(c.getValor()));
        return confiancaRepository.save(c);
    }
}