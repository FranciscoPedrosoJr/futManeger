package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.config.ConfigurarAdministradorInicialMigration;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.SecurityProperties;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConfigurarAdministradorInicialMigrationTest {
    private static final String ADMIN_EMAIL = "admin@teste.com";

    @Mock
    private TecnicoJpaRepository tecnicoRepository;

    private SecurityProperties properties;
    private ConfigurarAdministradorInicialMigration migration;

    @BeforeEach
    void configurar() {
        properties = new SecurityProperties();
        migration = new ConfigurarAdministradorInicialMigration(tecnicoRepository, properties);
    }

    @Test
    void promoveContaConfiguradaQuandoAindaNaoExisteAdministrador() {
        properties.setAdminEmail(ADMIN_EMAIL);
        TecnicoEntity tecnico = new TecnicoEntity(1L, "Administrador", ADMIN_EMAIL, "hash");
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);
        when(tecnicoRepository.findByEmail(ADMIN_EMAIL)).thenReturn(Optional.of(tecnico));

        migration.run(null);

        assertThat(tecnico.getPerfil()).isEqualTo(PerfilAcesso.ADMIN);
        verify(tecnicoRepository).save(tecnico);
    }

    @Test
    void preservaAdministradorExistente() {
        properties.setAdminEmail(ADMIN_EMAIL);
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(true);

        migration.run(null);

        verify(tecnicoRepository, never()).findByEmail(ADMIN_EMAIL);
        verify(tecnicoRepository, never()).save(any());
    }

    @Test
    void falhaQuandoContaConfiguradaNaoExiste() {
        properties.setAdminEmail(ADMIN_EMAIL);
        when(tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)).thenReturn(false);
        when(tecnicoRepository.findByEmail(ADMIN_EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> migration.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("não existe");
    }

    @Test
    void ignoraBootstrapSemEmailConfigurado() {
        migration.run(null);

        verifyNoInteractions(tecnicoRepository);
    }
}
