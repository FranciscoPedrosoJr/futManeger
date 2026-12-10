package com.futmaneger.transferencias;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.exception.AcessoNegadoException;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.transferencias.TransferenciaJogadorService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.HistoricoTransferenciaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoTransferenciaRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_transferencia;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class TransferenciaJogadorIntegrationTest {

    @Autowired
    private TransferenciaJogadorService service;
    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private JogadorJpaRepository jogadorRepository;
    @Autowired
    private HistoricoTransferenciaRepository historicoRepository;
    @Autowired
    private TransacaoFinanceiraRepository transacaoRepository;

    @Test
    void compraDebitaCompradorCreditaVendedorTrocaClubeERegistraHistoricoUnico() {
        ClubeEntity vendedor = clube("Vendedor", "1000");
        ClubeEntity comprador = clube("Comprador", "1000");
        Jogador jogador = jogador(vendedor, "300");

        service.transferir(jogador.getId(), comprador.getId(), null);

        assertThat(clubeRepository.findById(comprador.getId()).orElseThrow().getSaldo()).isEqualByComparingTo("700");
        assertThat(clubeRepository.findById(vendedor.getId()).orElseThrow().getSaldo()).isEqualByComparingTo("1300");
        assertThat(jogadorRepository.findById(jogador.getId()).orElseThrow().getClube().getId())
                .isEqualTo(comprador.getId());

        List<HistoricoTransferenciaEntity> historico = historicoPorJogador(jogador.getId());
        assertThat(historico).hasSize(1);
        assertThat(historico.get(0).getClubeVendedorId()).isEqualTo(vendedor.getId());
        assertThat(historico.get(0).getClubeCompradorId()).isEqualTo(comprador.getId());
        assertThat(historico.get(0).getValor()).isEqualByComparingTo("300");
    }

    @Test
    void compraDeAgenteLivreSoDebitaERegistraHistoricoSemVendedor() {
        ClubeEntity comprador = clube("Comprador livre", "1000");
        Jogador jogador = jogador(null, "400");

        service.transferir(jogador.getId(), comprador.getId(), null);

        assertThat(clubeRepository.findById(comprador.getId()).orElseThrow().getSaldo()).isEqualByComparingTo("600");
        List<HistoricoTransferenciaEntity> historico = historicoPorJogador(jogador.getId());
        assertThat(historico).hasSize(1);
        assertThat(historico.get(0).getClubeVendedorId()).isNull();
    }

    @Test
    void saldoInsuficienteNaoAlteraSaldoNemHistorico() {
        ClubeEntity vendedor = clube("Vendedor pobre", "100");
        ClubeEntity comprador = clube("Comprador pobre", "50");
        Jogador jogador = jogador(vendedor, "300");

        assertThatThrownBy(() -> service.transferir(jogador.getId(), comprador.getId(), null))
                .isInstanceOf(DadosInvalidosException.class);

        assertThat(historicoPorJogador(jogador.getId())).isEmpty();
        assertThat(clubeRepository.findById(vendedor.getId()).orElseThrow().getSaldo()).isEqualByComparingTo("100");
    }

    @Test
    void recusaComprarJogadorDoProprioClube() {
        ClubeEntity clube = clube("Mesmo clube", "1000");
        Jogador jogador = jogador(clube, "100");

        assertThatThrownBy(() -> service.transferir(jogador.getId(), clube.getId(), null))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void recusaVendaQuandoJogadorNaoPertenceMaisAoVendedorEsperado() {
        ClubeEntity dono = clube("Dono", "1000");
        ClubeEntity outro = clube("Outro", "1000");
        ClubeEntity comprador = clube("Comprador 3", "1000");
        Jogador jogador = jogador(dono, "100");

        assertThatThrownBy(() -> service.transferir(jogador.getId(), comprador.getId(), outro.getId()))
                .isInstanceOf(AcessoNegadoException.class);
    }

    private List<HistoricoTransferenciaEntity> historicoPorJogador(Long jogadorId) {
        return historicoRepository.findAll().stream()
                .filter(h -> jogadorId.equals(h.getJogadorId()))
                .toList();
    }

    private ClubeEntity clube(String nome, String saldo) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setSaldo(new BigDecimal(saldo));
        return clubeRepository.saveAndFlush(clube);
    }

    private Jogador jogador(ClubeEntity clube, String valor) {
        Jogador jogador = new Jogador();
        jogador.setNome("Jogador " + valor);
        jogador.setForca(70);
        jogador.setValorMercado(new BigDecimal(valor));
        jogador.setClube(clube);
        return jogadorRepository.saveAndFlush(jogador);
    }
}