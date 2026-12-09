package com.futmaneger.presentation.controller;

import com.futmaneger.application.dto.EscalacaoDisponibilidadeResponseDTO;
import com.futmaneger.application.dto.EscalacaoRequestDTO;
import com.futmaneger.application.dto.EscalacaoResponseDTO;
import com.futmaneger.application.usecase.escalacao.EscalacaoUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/escalacao")
@SecurityRequirement(name = "bearerAuth")
public class EscalacaoController {

    private final EscalacaoUseCase useCase;

    public EscalacaoController(EscalacaoUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/disponibilidade")
    @Operation(
            summary = "Consulta formações viáveis para o elenco do clube autenticado",
            description = "Informa jogadores por setor e reforços necessários por formação"
    )
    @ApiResponse(
            responseCode = "200",
            description = "OK",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = EscalacaoDisponibilidadeResponseDTO.class)
            )
    )
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    public ResponseEntity<EscalacaoDisponibilidadeResponseDTO> consultarDisponibilidade() {
        return ResponseEntity.ok(useCase.consultarDisponibilidade());
    }

    @PostMapping
    @Operation(summary = "Define a escalação do clube autenticado")
    @ApiResponse(
            responseCode = "200",
            description = "OK",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = EscalacaoResponseDTO.class)
            )
    )
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public ResponseEntity<EscalacaoResponseDTO> escalar(@RequestBody EscalacaoRequestDTO request) {
        EscalacaoResponseDTO response = useCase.escalar(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/teste")
    @Operation(summary = "Define a escalação do clube autenticado (alias de teste)")
    @ApiResponse(
            responseCode = "200",
            description = "OK",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = EscalacaoResponseDTO.class)
            )
    )
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public ResponseEntity<EscalacaoResponseDTO> escalarNovo(@RequestBody EscalacaoRequestDTO request) {
        EscalacaoResponseDTO response = useCase.escalar(request);
        return ResponseEntity.ok(response);
    }
}
