package com.futmaneger.application.usecase.auth;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.UsuarioAutenticado;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class ClubeDoUsuarioService {
    private final TecnicoJpaRepository tecnicoRepository;
    private final ClubeJpaRepository clubeRepository;

    public ClubeDoUsuarioService(
            TecnicoJpaRepository tecnicoRepository,
            ClubeJpaRepository clubeRepository
    ) {
        this.tecnicoRepository = tecnicoRepository;
        this.clubeRepository = clubeRepository;
    }

    public Optional<Long> obterTecnicoIdAutenticado() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null) {
            return Optional.empty();
        }
        if (autenticacao.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return Optional.of(usuario.tecnicoId());
        }
        if (autenticacao.getPrincipal() instanceof UserDetails usuario) {
            return tecnicoRepository.findByEmail(usuario.getUsername()).map(tecnico -> tecnico.getId());
        }
        return Optional.empty();
    }

    public Optional<ClubeEntity> obterClubeDoUsuarioAutenticado() {
        return obterTecnicoIdAutenticado()
                .flatMap(clubeRepository::findByTecnico_Id);
    }

    public ClubeEntity obterClubeObrigatorio() {
        return obterClubeDoUsuarioAutenticado()
                .orElseThrow(() -> new DadosInvalidosException(
                        "O técnico autenticado não possui clube vinculado"
                ));
    }
}
