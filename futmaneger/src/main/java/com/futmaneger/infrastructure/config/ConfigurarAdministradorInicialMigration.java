package com.futmaneger.infrastructure.config;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.SecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ConfigurarAdministradorInicialMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ConfigurarAdministradorInicialMigration.class);

    private final TecnicoJpaRepository tecnicoRepository;
    private final SecurityProperties securityProperties;

    public ConfigurarAdministradorInicialMigration(
            TecnicoJpaRepository tecnicoRepository,
            SecurityProperties securityProperties
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.securityProperties = securityProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String adminEmail = securityProperties.getAdminEmail();
        if (adminEmail == null || adminEmail.isBlank()) {
            return;
        }
        if (tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)) {
            return;
        }

        TecnicoEntity administrador = tecnicoRepository.findByEmail(adminEmail.trim())
                .orElseThrow(() -> new IllegalStateException(
                        "A conta definida em FUTMANEGER_SECURITY_ADMIN_EMAIL não existe"
                ));
        administrador.setPerfil(PerfilAcesso.ADMIN);
        tecnicoRepository.save(administrador);
        LOG.info("Conta administrativa inicial configurada");
    }
}
