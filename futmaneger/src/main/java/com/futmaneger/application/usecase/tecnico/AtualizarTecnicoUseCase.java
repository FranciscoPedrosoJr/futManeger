package com.futmaneger.application.usecase.tecnico;

import com.futmaneger.application.dto.AtualizarTecnicoRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.EmailJaCadastradoException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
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
            String emailNormalizado = request.email().trim().toLowerCase(Locale.ROOT);
            validarEmailDisponivel(emailNormalizado, tecnicoId);
            tecnico.setEmail(emailNormalizado);
        }

        if (request.senha() != null) {
            validarSenha(request.senha());
            tecnico.atualizarSenha(passwordEncoder.encode(request.senha()));
        }

        try {
            return tecnicoJpaRepository.saveAndFlush(tecnico);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailJaCadastradoException();
        }
    }

    private void validarEmailDisponivel(String email, Long tecnicoId) {
        if (tecnicoJpaRepository.existsByEmailIgnoreCaseAndIdNot(email, tecnicoId)) {
            throw new EmailJaCadastradoException();
        }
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
