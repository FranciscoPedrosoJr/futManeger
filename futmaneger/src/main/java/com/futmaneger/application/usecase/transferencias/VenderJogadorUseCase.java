package com.futmaneger.application.usecase.transferencias;

import com.futmaneger.application.dto.VendaJogadorResponseDTO;
import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.exception.SaldoInsuficienteException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class VenderJogadorUseCase {
    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final JogadorRepository jogadorRepository;
    private final ClubeJpaRepository clubeRepository;
    private final TransferenciaJogadorService transferenciaService;

    public VenderJogadorUseCase(
            ClubeDoUsuarioService clubeDoUsuarioService,
            JogadorRepository jogadorRepository,
            ClubeJpaRepository clubeRepository,
            TransferenciaJogadorService transferenciaService
    ) {
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.jogadorRepository = jogadorRepository;
        this.clubeRepository = clubeRepository;
        this.transferenciaService = transferenciaService;
    }

    public VendaJogadorResponseDTO executar(Long jogadorId) {

        Jogador jogador = jogadorRepository.findById(jogadorId)
                .orElseThrow(() -> new NaoEncontradoException("Jogador não encontrado"));

        ClubeEntity clubeVendedor = jogador.getClube();
        if (clubeVendedor == null) {
            throw new DadosInvalidosException("Jogador não possui clube vinculado");
        }
        ClubeEntity clubeAutenticado = clubeDoUsuarioService.obterClubeObrigatorio();
        if (!clubeAutenticado.getId().equals(clubeVendedor.getId())) {
            throw new AcessoNegadoException("Só é possível vender jogadores do clube autenticado");
        }

        BigDecimal precoJogador = calcularPreco(jogador);

        List<ClubeEntity> clubesPossiveis = clubeRepository.findAll().stream()
                .filter(c -> !c.getId().equals(clubeVendedor.getId()))
                .filter(c -> c.getSaldo() != null && c.getSaldo().compareTo(precoJogador) >= 0)
                .filter(c -> mediaProxima(jogador, c))
                .toList();

        if (clubesPossiveis.isEmpty()) {
            throw new DadosInvalidosException("Nenhum clube elegível para comprar este jogador");
        }

        List<ClubeEntity> candidatos = clubesPossiveis.stream()
                .sorted(Comparator.comparing((ClubeEntity c) -> necessidade(jogador, c)).reversed())
                .toList();

        String motivo = "Jogador se enquadra no perfil do clube";

        // Os saldos acima foram lidos sem lock. Se algum candidato perder o saldo antes da
        // transferência, ela é desfeita por completo e tentamos o próximo clube.
        for (ClubeEntity clubeComprador : candidatos) {
            try {
                transferenciaService.transferir(jogador.getId(), clubeComprador.getId(), clubeAutenticado.getId());
            } catch (SaldoInsuficienteException e) {
                continue;
            }
            return new VendaJogadorResponseDTO(
                    jogador.getId(),
                    jogador.getNome(),
                    clubeVendedor.getNome(),
                    clubeComprador.getNome(),
                    precoJogador,
                    motivo
            );
        }
        throw new DadosInvalidosException("Nenhum clube elegível para comprar este jogador");
    }
    private BigDecimal calcularPreco(Jogador jogador) {
        BigDecimal valorDeMercado = jogador.getValorMercado();
        return valorDeMercado;
    }

    private double mediaElenco(ClubeEntity clube) {
        Double media = clubeRepository.calcularMediaForca(clube.getId());
        return media != null ? media : 0.0;
    }

    private boolean mediaProxima(Jogador jogador, ClubeEntity clube) {
        double media = mediaElenco(clube);
        return Math.abs(media - jogador.getForca()) <= 10;
    }

    private double necessidade(Jogador jogador, ClubeEntity clube) {
        return jogador.getForca() - mediaElenco(clube);
    }

}
