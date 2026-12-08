package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.futmaneger.infrastructure.config.CodificarSenhasLegadasMigration;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class CodificarSenhasLegadasMigrationTest {
    private static final String SENHA_LEGADA = "senha-em-texto-puro";

    @Mock
    private TecnicoJpaRepository tecnicoRepository;

    private PasswordEncoder passwordEncoder;
    private CodificarSenhasLegadasMigration migration;

    @BeforeEach
    void configurar() {
        passwordEncoder = new BCryptPasswordEncoder();
        migration = new CodificarSenhasLegadasMigration(tecnicoRepository, passwordEncoder);
    }

    @Test
    void codificaApenasSenhasQueAindaEstaoEmTextoPuro() {
        TecnicoEntity tecnicoLegado = new TecnicoEntity(1L, "Legado", "legado@teste.com", SENHA_LEGADA);
        String hashExistente = passwordEncoder.encode("senha-ja-codificada");
        TecnicoEntity tecnicoAtual = new TecnicoEntity(2L, "Atual", "atual@teste.com", hashExistente);
        when(tecnicoRepository.findAll()).thenReturn(List.of(tecnicoLegado, tecnicoAtual));

        migration.afterSingletonsInstantiated();

        assertThat(passwordEncoder.matches(SENHA_LEGADA, tecnicoLegado.getSenha())).isTrue();
        assertThat(tecnicoLegado.getVersaoToken()).isEqualTo(1L);
        assertThat(tecnicoAtual.getSenha()).isEqualTo(hashExistente);
        assertThat(tecnicoAtual.getVersaoToken()).isZero();
        verify(tecnicoRepository).saveAll(List.of(tecnicoLegado));
    }

    @Test
    void naoGravaQuandoTodasAsSenhasJaUsamBcrypt() {
        String hashExistente = passwordEncoder.encode("senha-ja-codificada");
        TecnicoEntity tecnico = new TecnicoEntity(1L, "Atual", "atual@teste.com", hashExistente);
        when(tecnicoRepository.findAll()).thenReturn(List.of(tecnico));

        migration.afterSingletonsInstantiated();

        verify(tecnicoRepository).findAll();
        verifyNoMoreInteractions(tecnicoRepository);
    }
}
