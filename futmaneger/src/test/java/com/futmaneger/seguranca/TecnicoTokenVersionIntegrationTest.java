package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.RollbackException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_token_version;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class TecnicoTokenVersionIntegrationTest {
    @Autowired
    private TecnicoJpaRepository tecnicoRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void impedeQueAtualizacoesConcorrentesPercamARevogacao() {
        TecnicoEntity tecnico = tecnicoRepository.saveAndFlush(new TecnicoEntity(
                null,
                "Técnico Concorrente",
                "concorrente@teste.com",
                passwordEncoder.encode("senha-original")
        ));
        EntityManager primeiroEntityManager = entityManagerFactory.createEntityManager();
        EntityManager segundoEntityManager = entityManagerFactory.createEntityManager();

        try {
            primeiroEntityManager.getTransaction().begin();
            segundoEntityManager.getTransaction().begin();
            TecnicoEntity primeiraAtualizacao = primeiroEntityManager.find(TecnicoEntity.class, tecnico.getId());
            TecnicoEntity segundaAtualizacao = segundoEntityManager.find(TecnicoEntity.class, tecnico.getId());

            primeiraAtualizacao.atualizarSenha(passwordEncoder.encode("primeira-senha-nova"));
            primeiroEntityManager.getTransaction().commit();

            segundaAtualizacao.atualizarSenha(passwordEncoder.encode("segunda-senha-nova"));
            assertThatThrownBy(() -> segundoEntityManager.getTransaction().commit())
                    .isInstanceOf(RollbackException.class);
        } finally {
            primeiroEntityManager.close();
            segundoEntityManager.close();
        }

        assertThat(tecnicoRepository.findById(tecnico.getId()).orElseThrow().getVersaoToken())
                .isEqualTo(1L);
    }
}
