package com.futmaneger.application.usecase.auth;

import com.futmaneger.application.exception.AutenticacaoException;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.domain.repository.TecnicoRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AutenticarTecnicoUseCase {

    private final TecnicoRepository tecnicoRepository;
    private final PasswordEncoder passwordEncoder;

    public AutenticarTecnicoUseCase(
            TecnicoRepository tecnicoRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Tecnico autenticar(String email, String senha) {
        return tecnicoRepository.buscarPorEmail(email)
                .filter(tecnico -> senhaCorresponde(senha, tecnico.getSenha()))
                .orElseThrow(() -> new AutenticacaoException("Não foi possível realizar o login. Tente novamente."));
    }

    private boolean senhaCorresponde(String senhaInformada, String senhaCodificada) {
        if (senhaInformada == null || senhaCodificada == null) {
            return false;
        }
        return passwordEncoder.matches(senhaInformada, senhaCodificada);
    }
}
