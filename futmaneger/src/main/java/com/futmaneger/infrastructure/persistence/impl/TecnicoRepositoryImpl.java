package com.futmaneger.infrastructure.persistence.impl;

import com.futmaneger.application.exception.EmailJaCadastradoException;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.domain.repository.TecnicoRepository;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TecnicoRepositoryImpl implements TecnicoRepository {
    private final TecnicoJpaRepository tecnicoJpaRepository;

    @Override
    public Tecnico salvar(Tecnico tecnico) {
        TecnicoEntity entity = new TecnicoEntity(
                tecnico.getId(),
                tecnico.getNome(),
                tecnico.getEmail(),
                tecnico.getSenha(),
                tecnico.getPerfil(),
                tecnico.getVersaoToken()
        );
        try {
            TecnicoEntity salvo = tecnicoJpaRepository.saveAndFlush(entity);
            return mapear(salvo);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailJaCadastradoException();
        }
    }

    @Override
    public Optional<Tecnico> buscarPorEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return tecnicoJpaRepository.findByEmailIgnoreCase(email.trim())
                .map(this::mapear);
    }

    @Override
    public Optional<Tecnico> buscaPorId(Long tecnicoId) {
        return tecnicoJpaRepository.findById(tecnicoId)
                .map(this::mapear);
    }

    private Tecnico mapear(TecnicoEntity entity) {
        return new Tecnico(
                entity.getId(),
                entity.getNome(),
                entity.getEmail(),
                entity.getSenha(),
                entity.getPerfil(),
                entity.getVersaoToken()
        );
    }
}
