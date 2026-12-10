package com.futmaneger.application.usecase.transferencias;

import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.application.usecase.financeiro.MovimentacaoFinanceiraService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.CategoriaTransacao;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.HistoricoTransferenciaEntity;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoTransferenciaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fluxo único e transacional de transferência de jogador, usado por compra e venda.
 *
 * <p>Bloqueia (lock pessimista) o jogador e os clubes envolvidos, debita o comprador,
 * credita o vendedor (quando existe), troca o clube do jogador e grava um único
 * registro de histórico. Jogadores sem clube (agentes livres) podem ser comprados:
 * nesse caso só há débito e o histórico fica sem vendedor.
 */
@Service
public class TransferenciaJogadorService {

    private final EntityManager entityManager;
    private final JogadorRepository jogadorRepository;
    private final MovimentacaoFinanceiraService movimentacaoFinanceira;
    private final HistoricoTransferenciaRepository historicoRepository;

    public TransferenciaJogadorService(
            EntityManager entityManager,
            JogadorRepository jogadorRepository,
            MovimentacaoFinanceiraService movimentacaoFinanceira,
            HistoricoTransferenciaRepository historicoRepository
    ) {
        this.entityManager = entityManager;
        this.jogadorRepository = jogadorRepository;
        this.movimentacaoFinanceira = movimentacaoFinanceira;
        this.historicoRepository = historicoRepository;
    }

    public record ResultadoTransferencia(
            Jogador jogador,
            ClubeEntity clubeVendedor,
            ClubeEntity clubeComprador,
            BigDecimal valor,
            TransacaoFinanceiraEntity transacaoComprador
    ) {
    }

    /**
     * @param vendedorEsperadoId quando informado, exige que o jogador ainda pertença a esse
     *                           clube depois do bloqueio (usado pela venda); pode ser nulo
     */
    @Transactional
    public ResultadoTransferencia transferir(Long jogadorId, Long clubeCompradorId, Long vendedorEsperadoId) {
        Jogador jogador = bloquear(Jogador.class, jogadorId, "Jogador não encontrado");

        Long vendedorId = jogador.getClube() == null ? null : jogador.getClube().getId();

        if (vendedorEsperadoId != null && !vendedorEsperadoId.equals(vendedorId)) {
            throw new AcessoNegadoException("Só é possível vender jogadores do clube autenticado");
        }
        if (Objects.equals(vendedorId, clubeCompradorId)) {
            throw new DadosInvalidosException("O jogador já pertence ao clube autenticado");
        }

        BigDecimal preco = jogador.getValorMercado();
        if (preco == null) {
            throw new DadosInvalidosException(
                    "O jogador " + jogador.getNome() + " não possui valor de mercado"
            );
        }

        // Ordem crescente de id nos locks evita deadlock entre transferências cruzadas.
        ClubeEntity comprador;
        ClubeEntity vendedor = null;
        if (vendedorId == null) {
            comprador = bloquearClube(clubeCompradorId);
        } else if (clubeCompradorId < vendedorId) {
            comprador = bloquearClube(clubeCompradorId);
            vendedor = bloquearClube(vendedorId);
        } else {
            vendedor = bloquearClube(vendedorId);
            comprador = bloquearClube(clubeCompradorId);
        }

        TransacaoFinanceiraEntity transacaoComprador = movimentacaoFinanceira.debitar(
                comprador,
                preco,
                CategoriaTransacao.TRANSFERENCIA,
                "Compra do jogador: " + jogador.getNome(),
                jogador.getId()
        );
        if (vendedor != null) {
            movimentacaoFinanceira.creditar(
                    vendedor,
                    preco,
                    CategoriaTransacao.TRANSFERENCIA,
                    "Venda do jogador: " + jogador.getNome(),
                    jogador.getId()
            );
        }

        jogador.setClube(comprador);
        jogadorRepository.save(jogador);

        HistoricoTransferenciaEntity historico = new HistoricoTransferenciaEntity();
        historico.setJogadorId(jogador.getId());
        historico.setClubeVendedorId(vendedorId);
        historico.setClubeCompradorId(comprador.getId());
        historico.setValor(preco);
        historico.setData(LocalDateTime.now());
        historicoRepository.save(historico);

        return new ResultadoTransferencia(jogador, vendedor, comprador, preco, transacaoComprador);
    }

    private ClubeEntity bloquearClube(Long id) {
        return bloquear(ClubeEntity.class, id, "Clube não encontrado");
    }

    /**
     * Carrega a entidade e aplica lock de escrita com refresh, garantindo estado atual mesmo
     * se ela já estiver no contexto de persistência da transação.
     */
    private <T> T bloquear(Class<T> tipo, Long id, String mensagemNaoEncontrado) {
        T entidade = entityManager.find(tipo, id);
        if (entidade == null) {
            throw new NaoEncontradoException(mensagemNaoEncontrado);
        }
        entityManager.refresh(entidade, LockModeType.PESSIMISTIC_WRITE);
        return entidade;
    }
}
