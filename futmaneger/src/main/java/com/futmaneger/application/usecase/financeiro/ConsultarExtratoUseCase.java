package com.futmaneger.application.usecase.financeiro;

import com.futmaneger.application.dto.ExtratoClubeResponseDTO;
import com.futmaneger.application.dto.ExtratoItemResponseDTO;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ConsultarExtratoUseCase {
    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final ClubeJpaRepository clubeRepository;
    private final TransacaoFinanceiraRepository transacaoRepository;

    public ConsultarExtratoUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            ClubeJpaRepository clubeRepository,
            TransacaoFinanceiraRepository transacaoRepository
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.clubeRepository = clubeRepository;
        this.transacaoRepository = transacaoRepository;
    }

    public ExtratoClubeResponseDTO executar(Long clubeId) {
        ClubeEntity clube = clubeRepository.findById(clubeId)
                .orElseThrow(() -> new NaoEncontradoException("Clube não encontrado"));
        return montarExtrato(clube);
    }

    public ExtratoClubeResponseDTO executarParaUsuario() {
        return montarExtrato(clubeDoUsuarioService.obterClubeObrigatorio());
    }

    private ExtratoClubeResponseDTO montarExtrato(ClubeEntity clube) {
        List<ExtratoItemResponseDTO> itens = transacaoRepository
                .findByClubeIdOrderByDataDesc(clube.getId()).stream()
                .map(this::mapearItem)
                .toList();
        return new ExtratoClubeResponseDTO(clube.getId(), clube.getNome(), clube.getSaldo(), itens);
    }

    private ExtratoItemResponseDTO mapearItem(TransacaoFinanceiraEntity transacao) {
        return new ExtratoItemResponseDTO(
                transacao.getId(),
                transacao.getValor(),
                transacao.getCategoria(),
                transacao.getDescricao(),
                transacao.getJogadorId(),
                transacao.getData()
        );
    }
}
