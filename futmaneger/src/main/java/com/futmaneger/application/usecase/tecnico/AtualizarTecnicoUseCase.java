package com.futmaneger.application.usecase.tecnico;

import com.futmaneger.application.dto.AtualizarTecnicoRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AtualizarTecnicoUseCase {
    private final TecnicoJpaRepository tecnicoJpaRepository;
    private final PasswordEncoder passwordEncoder;

    public AtualizarTecnicoUseCase(
            TecnicoJpaRepository tecnicoJpaRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.tecnicoJpaRepository = tecnicoJpaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public TecnicoEntity atualizar(Long tecnicoId, AtualizarTecnicoRequestDTO request) {
        TecnicoEntity tecnico = tecnicoJpaRepository.findById(tecnicoId)
                .orElseThrow(() -> new NaoEncontradoException("Tecnico não encontrado"));

        if (request.nome() != null) {
            tecnico.setNome(request.nome());
        }

        if (request.email() != null) {
            validarEmail(request.email());
            tecnico.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        }

        if (request.senha() != null) {
            validarSenha(request.senha());
            tecnico.atualizarSenha(passwordEncoder.encode(request.senha()));
        }

        return tecnicoJpaRepository.saveAndFlush(tecnico);
    }

    private void validarEmail(String email) {
        if (email.isBlank()) {
            throw new DadosInvalidosException("O e-mail não pode ficar vazio");
        }
    }

    private void validarSenha(String senha) {
        if (senha.isBlank()) {
            throw new DadosInvalidosException("A senha não pode ficar vazia");
        }
    }
}
