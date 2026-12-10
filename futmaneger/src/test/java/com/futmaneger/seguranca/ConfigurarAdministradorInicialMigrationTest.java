package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.config.ConfigurarAdministradorInicialMigration;
import com.futmaneger.infrastructure.config.NormalizarEmailsTecnicosMigration;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.SecurityProperties;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class ConfigurarAdministradorInicialMigrationTest {
    private static final String ADMIN_EMAIL = "admin@teste.com";
    private static final String ADMIN_PASSWORD = "senha-segura-123";

    @Mock
    private TecnicoJpaRepository tecnicoRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private NormalizarEmailsTecnicosMigration normalizarEmails;

    private SecurityProperties properties;
    private ConfigurarAdministradorInicialMigration migration;

    @BeforeEach
    void configurar() {
        properties = new SecurityProperties();
        migration = new ConfigurarAdministradorInicialMigration(
                tecnicoRepository,
                properties,
                passwordEncoder,
                normalizarEmails
        );
    }

    @Test
    void promoveContaExistenteEInvalidaTokensAnteriores() {
        properties.setAdminEmail(ADMIN_EMAIL);
        TecnicoEntity tecnico = new TecnicoEntity(1L, "Administrador", ADMIN_EMAIL, "hash");
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);
        when(tecnicoRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.of(tecnico));

        migration.afterSingletonsInstantiated();

        assertThat(tecnico.getPerfil()).isEqualTo(PerfilAcesso.ADMIN);
        assertThat(tecnico.getVersaoToken()).isEqualTo(1L);
        verify(normalizarEmails).executar();
        verify(tecnicoRepository).saveAndFlush(tecnico);
    }

    @Test
    void criaAdministradorEmBaseVazia() {
        properties.setAdminEmail(ADMIN_EMAIL);
        properties.setAdminName("Admin Inicial");
        properties.setAdminPassword(ADMIN_PASSWORD);
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);
        when(tecnicoRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(ADMIN_PASSWORD)).thenReturn("hash-bcrypt");
        ArgumentCaptor<TecnicoEntity> captor = ArgumentCaptor.forClass(TecnicoEntity.class);

        migration.afterSingletonsInstantiated();

        verify(tecnicoRepository).saveAndFlush(captor.capture());
        TecnicoEntity administrador = captor.getValue();
        assertThat(administrador.getNome()).isEqualTo("Admin Inicial");
        assertThat(administrador.getEmail()).isEqualTo(ADMIN_EMAIL);
        assertThat(administrador.getSenha()).isEqualTo("hash-bcrypt");
        assertThat(administrador.getPerfil()).isEqualTo(PerfilAcesso.ADMIN);
    }

    @Test
    void preservaAdministradorExistente() {
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(true);

        migration.afterSingletonsInstantiated();

        verify(tecnicoRepository, never()).findByEmailIgnoreCase(any());
        verify(tecnicoRepository, never()).saveAndFlush(any());
    }

    @Test
    void recusaCriacaoSemSenhaForte() {
        properties.setAdminEmail(ADMIN_EMAIL);
        properties.setAdminPassword("curta");
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);
        when(tecnicoRepository.findByEmailIgnoreCase(ADMIN_EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(migration::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("12 caracteres");
    }

    @Test
    void exigeConfiguracaoQuandoNaoExisteAdministrador() {
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);

        assertThatThrownBy(migration::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FUTMANEGER_SECURITY_ADMIN_EMAIL");
    }

    @Test
    void permiteDesabilitarExigenciaEmTestes() {
        properties.setRequireAdmin(false);
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);

        migration.afterSingletonsInstantiated();

        verify(tecnicoRepository).existsByPerfil(PerfilAcesso.ADMIN);
        verifyNoMoreInteractions(tecnicoRepository);
    }
}
