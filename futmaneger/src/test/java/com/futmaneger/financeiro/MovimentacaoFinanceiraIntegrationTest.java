package com.futmaneger.financeiro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.dto.ExtratoClubeResponseDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.financeiro.ConsultarExtratoUseCase;
import com.futmaneger.application.usecase.financeiro.MovimentacaoFinanceiraService;
import com.futmaneger.infrastructure.persistence.entity.CategoriaTransacao;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_financeiro;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class MovimentacaoFinanceiraIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private MovimentacaoFinanceiraService movimentacao;
    @Autowired
    private ConsultarExtratoUseCase consultarExtrato;

    @Test
    void creditarDebitarEAjustarRegistramExtratoEAtualizamSaldo() {
        ClubeEntity clube = new ClubeEntity("Clube Teste", "SP", "Brasil");
        clube.setSaldo(new BigDecimal("1000"));
        clube = clubeRepository.save(clube);

        movimentacao.creditar(clube, new BigDecimal("500"), CategoriaTransacao.PREMIACAO, "Premiação", null);
        movimentacao.debitar(clube, new BigDecimal("200"), CategoriaTransacao.SALARIO, "Salários", null);
        movimentacao.ajustar(clube, new BigDecimal("-100"), "Ajuste");

        ClubeEntity atualizado = clubeRepository.findById(clube.getId()).orElseThrow();
        assertThat(atualizado.getSaldo()).isEqualByComparingTo("1200");

        ExtratoClubeResponseDTO extrato = consultarExtrato.executar(clube.getId());
        assertThat(extrato.transacoes()).hasSize(3);
        assertThat(extrato.saldoAtual()).isEqualByComparingTo("1200");
    }

    @Test
    void debitarSemSaldoLancaExcecao() {
        ClubeEntity clube = new ClubeEntity("Clube Pobre", "SP", "Brasil");
        clube.setSaldo(new BigDecimal("50"));
        ClubeEntity salvo = clubeRepository.save(clube);

        assertThatThrownBy(() ->
                movimentacao.debitar(salvo, new BigDecimal("100"), CategoriaTransacao.TRANSFERENCIA, "Compra", null))
                .isInstanceOf(DadosInvalidosException.class);
    }

    @Test
    void ajusteQueDeixariaSaldoNegativoLancaExcecao() {
        ClubeEntity clube = new ClubeEntity("Clube Saldo Baixo", "SP", "Brasil");
        clube.setSaldo(new BigDecimal("30"));
        ClubeEntity salvo = clubeRepository.save(clube);

        assertThatThrownBy(() -> movimentacao.ajustar(salvo, new BigDecimal("-100"), "Ajuste invalido"))
                .isInstanceOf(DadosInvalidosException.class);
    }
}
