package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.MetasDiretoriaResponseDTO;
import com.futmaneger.application.dto.MetasDiretoriaResponseDTO.MetaCampeonato;
import com.futmaneger.application.dto.MetasDiretoriaResponseDTO.MetaGeral;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaGeralRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultarMetasDiretoriaUseCase {

    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final TemporadaJpaRepository temporadaRepository;
    private final MetaCampeonatoRepository metaRepository;
    private final MetaGeralRepository metaGeralRepository;
    private final EdicaoCampeonatoRepository edicaoRepository;

    public ConsultarMetasDiretoriaUseCase(ClubeDoUsuarioService clubeDoUsuarioService,
                                          TemporadaJpaRepository temporadaRepository,
                                          MetaCampeonatoRepository metaRepository,
                                          MetaGeralRepository metaGeralRepository,
                                          EdicaoCampeonatoRepository edicaoRepository) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.temporadaRepository = temporadaRepository;
        this.metaRepository = metaRepository;
        this.metaGeralRepository = metaGeralRepository;
        this.edicaoRepository = edicaoRepository;
    }

    @Transactional(readOnly = true)
    public MetasDiretoriaResponseDTO executarParaUsuario() {
        ClubeEntity clube = clubeDoUsuarioService.obterClubeObrigatorio();
        Long tecnicoId = clube.getTecnico().getId();
        TemporadaEntity temporada = temporadaRepository
                .findFirstByEstadoOrderByAnoDesc(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO).orElse(null);
        if (temporada == null) {
            return new MetasDiretoriaResponseDTO(clube.getId(), clube.getNome(), null, List.of(), null);
        }
        List<MetaCampeonato> campeonatos = metaRepository
                .findByTecnicoIdAndClubeIdAndTemporadaIdAndStatusNot(tecnicoId, clube.getId(), temporada.getId(),
                        StatusMeta.CANCELADA).stream()
                .map(m -> new MetaCampeonato(m.getId(), m.getEdicaoId(), nomeDoCampeonato(m.getEdicaoId()),
                        m.getAlvo(), m.getAlvo().getDescricao(), m.getStatus(), m.getPeso(), m.getForcaMedia(),
                        m.getPosicaoForca(), m.getTamanhoCampo()))
                .toList();
        MetaGeral geral = metaGeralRepository
                .findByTecnicoIdAndClubeIdAndTemporadaId(tecnicoId, clube.getId(), temporada.getId())
                .filter(m -> m.getStatus() != StatusMeta.CANCELADA)
                .map(m -> new MetaGeral(m.getId(), m.getTipo(), m.getTipo().getDescricao(), m.getStatus(),
                        m.getValorBase(), m.getValorAlvo()))
                .orElse(null);
        return new MetasDiretoriaResponseDTO(clube.getId(), clube.getNome(), temporada.getId(), campeonatos, geral);
    }

    private String nomeDoCampeonato(Long edicaoId) {
        return edicaoRepository.findById(edicaoId).map(e -> e.getCampeonato().getNome()).orElse(null);
    }
}