package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import java.util.Comparator;
import org.springframework.stereotype.Service;

/** Forca do clube: media dos 11 melhores jogadores. Com menos de 11, os que faltam contam zero. */
@Service
public class ForcaClubeService {

    public static final int TITULARES = 11;

    private final JogadorRepository jogadorRepository;

    public ForcaClubeService(JogadorRepository jogadorRepository) {
        this.jogadorRepository = jogadorRepository;
    }

    public double forca(ClubeEntity clube) {
        int soma = jogadorRepository.findByClube(clube).stream()
                .sorted(Comparator.comparingInt(Jogador::getForca).reversed())
                .limit(TITULARES)
                .mapToInt(Jogador::getForca)
                .sum();
        return (double) soma / TITULARES;
    }
}