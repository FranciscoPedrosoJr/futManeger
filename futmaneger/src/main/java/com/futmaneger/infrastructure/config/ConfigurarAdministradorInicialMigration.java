package com.futmaneger.infrastructure.config;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.SecurityProperties;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ConfigurarAdministradorInicialMigration implements SmartInitializingSingleton {
    private static final Logger LOG = LoggerFactory.getLogger(ConfigurarAdministradorInicialMigration.class);
    private static final int TAMANHO_MINIMO_SENHA = 12;

    private final TecnicoJpaRepository tecnicoRepository;
    private final SecurityProperties securityProperties;
    private final PasswordEncoder passwordEncoder;
    private final NormalizarEmailsTecnicosMigration normalizarEmails;

    public ConfigurarAdministradorInicialMigration(
            TecnicoJpaRepository tecnicoRepository,
            SecurityProperties securityProperties,
            PasswordEncoder passwordEncoder,
            NormalizarEmailsTecnicosMigration normalizarEmails
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.securityProperties = securityProperties;
        this.passwordEncoder = passwordEncoder;
        this.normalizarEmails = normalizarEmails;
    }

    @Override
    @Transactional
    public void afterSingletonsInstantiated() {
        normalizarEmails.executar();
        if (tecnicoRepository.existsByPerfil(PerfilAcesso.ADMIN)) {
            return;
        }

        String adminEmail = normalizarEmail(securityProperties.getAdminEmail());
        if (adminEmail == null) {
            validarAdministradorObrigatorio();
            return;
        }

        tecnicoRepository.findByEmailIgnoreCase(adminEmail)
                .ifPresentOrElse(
                        this::promoverContaExistente,
                        () -> criarAdministrador(adminEmail)
                );
    }

    private void validarAdministradorObrigatorio() {
        if (securityProperties.isRequireAdmin()) {
            throw new IllegalStateException(
                    "Defina FUTMANEGER_SECURITY_ADMIN_EMAIL para configurar o primeiro administrador"
            );
        }
    }

    private void promoverContaExistente(TecnicoEntity tecnico) {
        tecnico.alterarPerfil(PerfilAcesso.ADMIN);
        tecnicoRepository.saveAndFlush(tecnico);
        LOG.info("Conta administrativa existente promovida");
    }

    private void criarAdministrador(String email) {
        String senha = securityProperties.getAdminPassword();
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new IllegalStateException(
                    "FUTMANEGER_SECURITY_ADMIN_PASSWORD precisa ter pelo menos 12 caracteres"
            );
        }

        String nome = securityProperties.getAdminName();
        if (nome == null || nome.isBlank()) {
            nome = "Administrador";
        }
        TecnicoEntity administrador = new TecnicoEntity(
                null,
                nome.trim(),
                email,
                passwordEncoder.encode(senha),
                PerfilAcesso.ADMIN
        );
        tecnicoRepository.saveAndFlush(administrador);
        LOG.info("Conta administrativa inicial criada");
    }

    private String normalizarEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
