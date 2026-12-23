package com.futmaneger.presentation.controller;

import com.futmaneger.application.dto.ClubeDisponivelResponseDTO;
import com.futmaneger.application.dto.ConfiancaResponseDTO;
import com.futmaneger.application.dto.EscolherClubeRequestDTO;
import com.futmaneger.application.dto.MensagemDiretoriaResponseDTO;
import com.futmaneger.application.dto.MensagemResponseDTO;
import com.futmaneger.application.dto.MetasDiretoriaResponseDTO;
import com.futmaneger.application.usecase.diretoria.ClubesDisponiveisUseCase;
import com.futmaneger.application.usecase.diretoria.ConsultarConfiancaUseCase;
import com.futmaneger.application.usecase.diretoria.ConsultarMetasDiretoriaUseCase;
import com.futmaneger.application.usecase.diretoria.MensagensDiretoriaUseCase;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/diretoria")
@SecurityRequirement(name = "bearerAuth")
public class DiretoriaController {

    private final ConsultarMetasDiretoriaUseCase consultarMetas;
    private final ConsultarConfiancaUseCase consultarConfianca;
    private final MensagensDiretoriaUseCase mensagens;
    private final ClubesDisponiveisUseCase clubesDisponiveis;

    @GetMapping("/metas")
    public ResponseEntity<MetasDiretoriaResponseDTO> metas() {
        return ResponseEntity.ok(consultarMetas.executarParaUsuario());
    }

    @GetMapping("/confianca")
    public ResponseEntity<ConfiancaResponseDTO> confianca() {
        return ResponseEntity.ok(consultarConfianca.executarParaUsuario());
    }

    @GetMapping("/mensagens")
    public ResponseEntity<List<MensagemDiretoriaResponseDTO>> mensagens(
            @RequestParam(defaultValue = "false") boolean apenasNaoLidas) {
        return ResponseEntity.ok(mensagens.listar(apenasNaoLidas));
    }

    @PatchMapping("/mensagens/{id}/lida")
    public ResponseEntity<MensagemDiretoriaResponseDTO> marcarComoLida(@PathVariable Long id) {
        return ResponseEntity.ok(mensagens.marcarComoLida(id));
    }

    @GetMapping("/clubes-disponiveis")
    public ResponseEntity<List<ClubeDisponivelResponseDTO>> clubesDisponiveis() {
        return ResponseEntity.ok(clubesDisponiveis.listarParaUsuario());
    }

    @PostMapping("/clube")
    public ResponseEntity<MensagemResponseDTO> escolherClube(@Valid @RequestBody EscolherClubeRequestDTO request) {
        clubesDisponiveis.escolherParaUsuario(request.clubeId());
        return ResponseEntity.ok(new MensagemResponseDTO("Novo clube assumido com sucesso!"));
    }
}