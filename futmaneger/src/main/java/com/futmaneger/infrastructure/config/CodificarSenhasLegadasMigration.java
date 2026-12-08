package com.futmaneger.infrastructure.config;

import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CodificarSenhasLegadasMigration implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(CodificarSenhasLegadasMigration.class);
    private static final Pattern FORMATO_BCRYPT = Pattern.compile(
            "^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$"
    );

    private final TecnicoJpaRepository tecnicoRepository;
    private final PasswordEncoder passwordEncoder;

    public CodificarSenhasLegadasMigration(
            TecnicoJpaRepository tecnicoRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<TecnicoEntity> tecnicosComSenhaLegada = tecnicoRepository.findAll().stream()
                .filter(this::possuiSenhaLegada)
                .toList();

        if (tecnicosComSenhaLegada.isEmpty()) {
            return;
        }

        tecnicosComSenhaLegada.forEach(this::codificarSenha);
        tecnicoRepository.saveAll(tecnicosComSenhaLegada);
        LOG.info("Senhas legadas de {} técnicos foram codificadas", tecnicosComSenhaLegada.size());
    }

    private boolean possuiSenhaLegada(TecnicoEntity tecnico) {
        String senha = tecnico.getSenha();
        return senha != null && !FORMATO_BCRYPT.matcher(senha).matches();
    }

    private void codificarSenha(TecnicoEntity tecnico) {
        tecnico.setSenha(passwordEncoder.encode(tecnico.getSenha()));
    }
}
