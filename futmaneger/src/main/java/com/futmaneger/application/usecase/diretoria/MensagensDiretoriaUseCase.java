package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.MensagemDiretoriaResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import com.futmaneger.infrastructure.persistence.jpa.MensagemDiretoriaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MensagensDiretoriaUseCase {

    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final MensagemDiretoriaRepository repository;

    public MensagensDiretoriaUseCase(ClubeDoUsuarioService clubeDoUsuarioService,
                                     MensagemDiretoriaRepository repository) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<MensagemDiretoriaResponseDTO> listar(boolean apenasNaoLidas) {
        Long tecnicoId = tecnicoAutenticado();
        List<MensagemDiretoriaEntity> mensagens = apenasNaoLidas
                ? repository.findByTecnicoIdAndLidaFalseOrderByCriadaEmDescIdDesc(tecnicoId)
                : repository.findByTecnicoIdOrderByCriadaEmDescIdDesc(tecnicoId);
        return mensagens.stream().map(this::toDto).toList();
    }

    @Transactional
    public MensagemDiretoriaResponseDTO marcarComoLida(Long id) {
        MensagemDiretoriaEntity mensagem = repository.findByIdAndTecnicoId(id, tecnicoAutenticado())
                .orElseThrow(() -> new NaoEncontradoException("Mensagem não encontrada"));
        mensagem.setLida(true);
        return toDto(repository.save(mensagem));
    }

    private Long tecnicoAutenticado() {
        return clubeDoUsuarioService.obterTecnicoIdAutenticado()
                .orElseThrow(() -> new DadosInvalidosException("Técnico autenticado não identificado"));
    }

    private MensagemDiretoriaResponseDTO toDto(MensagemDiretoriaEntity m) {
        return new MensagemDiretoriaResponseDTO(m.getId(), m.getTipo(), m.getTitulo(), m.getTexto(), m.getClubeId(),
                m.getTemporadaId(), m.getDivida(), m.getLimiteDivida(), m.getConfianca(), m.getCriadaEm(),
                m.isLida());
    }
}