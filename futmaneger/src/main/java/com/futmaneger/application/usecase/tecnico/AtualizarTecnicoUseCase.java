package com.futmaneger.application.usecase.tecnico;

import com.futmaneger.application.dto.AtualizarTecnicoRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.NaoEncontradoException;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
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
            tecnico.setEmail(request.email());
        }

        if (request.senha() != null) {
            validarSenha(request.senha());
            tecnico.setSenha(passwordEncoder.encode(request.senha()));
        }

        return tecnicoJpaRepository.save(tecnico);
    }

    private void validarSenha(String senha) {
        if (senha.isBlank()) {
            throw new DadosInvalidosException("A senha não pode ficar vazia");
        }
    }
}
