package com.futmaneger.application.usecase.tecnico;

import com.futmaneger.application.dto.TecnicoDto;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.exception.EmailJaCadastradoException;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.domain.repository.TecnicoRepository;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CadastrarTecnicoUseCase {

    private final TecnicoRepository tecnicoRepository;
    private final PasswordEncoder passwordEncoder;

    public CadastrarTecnicoUseCase(
            TecnicoRepository tecnicoRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Tecnico executar(TecnicoDto dto) {
        validarCampos(dto);

        String emailNormalizado = dto.email().trim().toLowerCase(Locale.ROOT);
        validarEmailDisponivel(emailNormalizado);
        String senhaCodificada = passwordEncoder.encode(dto.senha());
        Tecnico tecnico = new Tecnico(dto.nome(), emailNormalizado, senhaCodificada);
        return tecnicoRepository.salvar(tecnico);
    }

    private void validarEmailDisponivel(String email) {
        if (tecnicoRepository.buscarPorEmail(email).isPresent()) {
            throw new EmailJaCadastradoException();
        }
    }

    private void validarCampos(TecnicoDto dto) {
        StringBuilder erros = new StringBuilder();

        if (dto.nome() == null || dto.nome().trim().isEmpty()) {
            erros.append("Nome é obrigatório. ");
        }

        if (dto.email() == null || dto.email().trim().isEmpty()) {
            erros.append("Email é obrigatório. ");
        }

        if (dto.senha() == null || dto.senha().trim().isEmpty()) {
            erros.append("Senha é obrigatória. ");
        }

        if (!erros.isEmpty()) {
            throw new DadosInvalidosException(erros.toString().trim());
        }
    }
}

