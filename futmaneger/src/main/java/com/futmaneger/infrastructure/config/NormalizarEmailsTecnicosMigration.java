package com.futmaneger.infrastructure.config;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NormalizarEmailsTecnicosMigration {
    private static final Logger LOG = LoggerFactory.getLogger(NormalizarEmailsTecnicosMigration.class);
    private static final String CONSTRAINT_EMAIL_NORMALIZADO = "CK_TECNICO_EMAIL_NORMALIZADO";

    private final JdbcTemplate jdbcTemplate;

    public NormalizarEmailsTecnicosMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void executar() {
        validarColisoes();
        int atualizados = jdbcTemplate.update("""
                UPDATE tecnicos
                   SET email = LOWER(TRIM(email))
                 WHERE email <> LOWER(TRIM(email))
                """);
        criarConstraintSeNecessario();
        if (atualizados > 0) {
            LOG.info("E-mails de {} técnicos foram normalizados", atualizados);
        }
    }

    private void validarColisoes() {
        List<String> colisoes = jdbcTemplate.queryForList("""
                SELECT LOWER(TRIM(email))
                  FROM tecnicos
                 GROUP BY LOWER(TRIM(email))
                HAVING COUNT(*) > 1
                """, String.class);
        if (!colisoes.isEmpty()) {
            throw new IllegalStateException(
                    "Existem contas com e-mails equivalentes por maiúsculas e minúsculas. "
                            + "Corrija as duplicidades antes de iniciar a aplicação."
            );
        }
    }

    private void criarConstraintSeNecessario() {
        Integer quantidade = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.table_constraints
                 WHERE table_name = 'TECNICOS'
                   AND constraint_name = ?
                """, Integer.class, CONSTRAINT_EMAIL_NORMALIZADO);
        if (quantidade != null && quantidade == 0) {
            jdbcTemplate.execute("""
                    ALTER TABLE tecnicos
                    ADD CONSTRAINT CK_TECNICO_EMAIL_NORMALIZADO
                    CHECK (email = LOWER(TRIM(email)))
                    """);
        }
    }
}
