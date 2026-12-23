package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.ConfiancaResponseDTO;
import com.futmaneger.application.dto.ConfiancaResponseDTO.Variacao;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ConfiancaTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoConfiancaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultarConfiancaUseCase {

    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final ConfiancaTecnicoRepository confiancaRepository;
    private final HistoricoConfiancaRepository historicoRepository;
    private final ConfiancaService confiancaService;
    private final DiretoriaProperties props;

    public ConsultarConfiancaUseCase(ClubeDoUsuarioService clubeDoUsuarioService,
                                     ConfiancaTecnicoRepository confiancaRepository,
                                     HistoricoConfiancaRepository historicoRepository,
                                     ConfiancaService confiancaService, DiretoriaProperties props) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.confiancaRepository = confiancaRepository;
        this.historicoRepository = historicoRepository;
        this.confiancaService = confiancaService;
        this.props = props;
    }

    /** Sem registro ainda (vinculo anterior a esta funcionalidade), devolve a confianca inicial sem historico. */
    @Transactional(readOnly = true)
    public ConfiancaResponseDTO executarParaUsuario() {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        Long tecnicoId = clube.getTecnico().getId();
        int valor = props.getConfiancaInicial();
        int jogos = 0;
        var atual = confiancaRepository.findByTecnicoIdAndClubeId(tecnicoId, clube.getId());
        if (atual.isPresent()) {
            valor = atual.get().getValor();
            jogos = atual.get().getJogosDesdeVinculo();
        }
        List<Variacao> historico = historicoRepository
                .findByTecnicoIdAndClubeIdOrderByIdDesc(tecnicoId, clube.getId()).stream()
                .map(h -> new Variacao(h.getImpacto(), h.getConfiancaResultante(), h.getMotivo(),
                        h.getDescricao(), h.getCriadoEm()))
                .toList();
        return new ConfiancaResponseDTO(clube.getId(), clube.getNome(), valor, confiancaService.faixaDe(valor),
                jogos <= props.getCarenciaJogos(), jogos, historico);
    }
}