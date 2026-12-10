package com.futmaneger.financeiro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.usecase.financeiro.MovimentacaoFinanceiraService;
import com.futmaneger.infrastructure.config.CorrecaoConstraintCategoriaTransacaoMigration;
import com.futmaneger.infrastructure.persistence.entity.CategoriaTransacao;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_constraint_categoria;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CorrecaoConstraintCategoriaTransacaoIntegrationTest {

    private static final String CHECK_LEGADO =
            "CATEGORIA IN ('TRANSFERENCIA', 'PREMIACAO', 'SALARIO', 'BILHETERIA', 'AJUSTE')";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private MovimentacaoFinanceiraService movimentacao;
    @Autowired
    private CorrecaoConstraintCategoriaTransacaoMigration migracao;

    @Test
    void baseComConstraintLegadaPassaAAceitarTodasAsCategorias() {
        substituirConstraintPor(CHECK_LEGADO);
        ClubeEntity clube = clubeRepository.save(new ClubeEntity("Clube Legado", "SP", "Brasil"));

        assertThatThrownBy(() -> movimentacao.creditar(
                clube, new BigDecimal("10"), CategoriaTransacao.COTA_TV, "Cota", null))
                .as("A constraint legada rejeita categorias novas")
                .isInstanceOf(RuntimeException.class);

        migracao.run(new DefaultApplicationArguments());

        for (CategoriaTransacao categoria : CategoriaTransacao.values()) {
            movimentacao.creditar(clube, new BigDecimal("10"), categoria, categoria.name(), null);
        }
        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM transacoes_financeiras WHERE clube_id = ?",
                Integer.class, clube.getId());
        assertThat(total).isEqualTo(CategoriaTransacao.values().length);
    }

    @Test
    void migracaoEhIdempotente() {
        migracao.run(new DefaultApplicationArguments());
        migracao.run(new DefaultApplicationArguments());

        List<String> constraints = jdbcTemplate.queryForList("""
                SELECT cc.constraint_name
                  FROM information_schema.check_constraints cc
                  JOIN information_schema.table_constraints tc
                    ON tc.constraint_name = cc.constraint_name
                 WHERE tc.table_name = 'TRANSACOES_FINANCEIRAS'
                   AND cc.check_clause LIKE '%CATEGORIA%'
                """, String.class);
        assertThat(constraints).hasSize(1);
    }

    private void substituirConstraintPor(String clausula) {
        List<String> existentes = jdbcTemplate.queryForList("""
                SELECT cc.constraint_name
                  FROM information_schema.check_constraints cc
                  JOIN information_schema.table_constraints tc
                    ON tc.constraint_name = cc.constraint_name
                 WHERE tc.table_name = 'TRANSACOES_FINANCEIRAS'
                   AND cc.check_clause LIKE '%CATEGORIA%'
                """, String.class);
        existentes.forEach(nome -> jdbcTemplate.execute(
                "ALTER TABLE transacoes_financeiras DROP CONSTRAINT \"" + nome + "\""));
        jdbcTemplate.execute(
                "ALTER TABLE transacoes_financeiras ADD CONSTRAINT ck_legado CHECK (" + clausula + ")");
    }
}
