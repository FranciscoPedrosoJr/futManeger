package com.futmaneger.presentation.controller;

import com.futmaneger.application.dto.AtualizarClubeRequestDTO;
import com.futmaneger.application.dto.AtualizarClubeResponseDTO;
import com.futmaneger.application.dto.AtualizarJogadorRequestDTO;
import com.futmaneger.application.dto.AtualizarPeriodoCampeonatoRequestDTO;
import com.futmaneger.application.dto.AtualizarPeriodoCampeonatoResponseDTO;
import com.futmaneger.application.dto.AtualizarSaldoRequestDTO;
import com.futmaneger.application.dto.AtualizarSaldoResponseDTO;
import com.futmaneger.application.dto.AtualizarTecnicoRequestDTO;
import com.futmaneger.application.dto.AtualizarTecnicoResponseDTO;
import com.futmaneger.application.dto.JogadorResponseDTO;
import com.futmaneger.application.usecase.campeonato.AtualizarPeriodoCampeonatoUseCase;
import com.futmaneger.application.usecase.clube.AtualizarClubeUseCase;
import com.futmaneger.application.usecase.clube.AtualizarSaldoClubeUseCase;
import com.futmaneger.application.usecase.jogador.AtualizarJogadorUseCase;
import com.futmaneger.application.usecase.tecnico.AtualizarTecnicoUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/editar")
@SecurityRequirement(name = "bearerAuth")
@RequiredArgsConstructor
public class EditarController {
    private final AtualizarJogadorUseCase atualizarJogadorUseCase;
    private final AtualizarClubeUseCase atualizarClubeUseCase;
    private final AtualizarTecnicoUseCase atualizarTecnicoUseCase;
    private final AtualizarSaldoClubeUseCase atualizarSaldoClubeUseCase;
    private final AtualizarPeriodoCampeonatoUseCase atualizarPeriodoCampeonatoUseCase;

    @PutMapping("/jogador/{id}")
    public ResponseEntity<JogadorResponseDTO> atualizarJogador(
            @PathVariable Long id,
            @RequestBody AtualizarJogadorRequestDTO request
    ) {
        Jogador j = atualizarJogadorUseCase.atualizar(id, request);

        return ResponseEntity.ok(new JogadorResponseDTO(
                j.getId(),
                j.getNome(),
                j.getPosicao(),
                j.getForca(),
                j.isDiferenciado(),
                j.isIdentificacaoComClube(),
                j.getClubeId().toString(),
                j.getValorMercado()
        ));
    }

    @PutMapping("/clube/{id}")
    public ResponseEntity<AtualizarClubeResponseDTO> atualizarClube(
            @PathVariable Long id,
            @RequestBody AtualizarClubeRequestDTO request
    ) {
        ClubeEntity clube = atualizarClubeUseCase.atualizar(id, request);

        return ResponseEntity.ok(new AtualizarClubeResponseDTO(
                clube.getId(),
                clube.getNome(),
                clube.getEstado(),
                clube.getPais(),
                clube.getSaldo(),
                clube.getTecnicoId()
        ));
    }

    @PutMapping("/tecnico/{id}")
    public ResponseEntity<AtualizarTecnicoResponseDTO> atualizarTecnico(
            @PathVariable Long id,
            @RequestBody AtualizarTecnicoRequestDTO request
    ) {
        TecnicoEntity tecnico = atualizarTecnicoUseCase.atualizar(id, request);

        return ResponseEntity.ok(new AtualizarTecnicoResponseDTO(
                tecnico.getId(),
                tecnico.getNome(),
                tecnico.getEmail()
        ));
    }

    @PatchMapping("/clube-saldo")
    public ResponseEntity<AtualizarSaldoResponseDTO> atualizarSaldo(@RequestBody AtualizarSaldoRequestDTO request) {
        var clubeAtualizado = atualizarSaldoClubeUseCase.executar(request);
        return ResponseEntity.ok(clubeAtualizado);
    }

    @PatchMapping("/campeonato/{id}/periodo")
    public ResponseEntity<AtualizarPeriodoCampeonatoResponseDTO> atualizarPeriodoCampeonato(
            @PathVariable Long id,
            @RequestBody AtualizarPeriodoCampeonatoRequestDTO request
    ) {
        return ResponseEntity.ok(atualizarPeriodoCampeonatoUseCase.executar(id, request));
    }
}
