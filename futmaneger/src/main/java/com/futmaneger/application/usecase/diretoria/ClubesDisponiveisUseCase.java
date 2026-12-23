package com.futmaneger.application.usecase.diretoria;

import com.futmaneger.application.dto.ClubeDisponivelResponseDTO;
import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO.Endividamento;
import com.futmaneger.application.dto.VinculoTecnicoClubeRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.application.usecase.financeiro.EndividamentoService;
import com.futmaneger.application.usecase.vinculo.VincularTecnicoAoClubeUseCase;
import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opcoes de novo clube para o tecnico demitido: clubes sem tecnico em situacao ruim (derrotas seguidas
 * ou financas em risco). Sem nenhum clube nesse perfil, oferece os clubes livres. O clube que
 * demitiu o tecnico fica fora durante a temporada da demissao.
 */
@Service
public class ClubesDisponiveisUseCase {

    private record Candidato(ClubeEntity clube, int derrotas, Endividamento endividamento, boolean emCrise) { }

    private final ClubeJpaRepository clubeRepository;
    private final TemporadaJpaRepository temporadaRepository;
    private final ClubeDoUsuarioService clubeDoUsuarioService;
    private final PosDemissaoService posDemissao;
    private final HistoricoResultadosService resultados;
    private final EndividamentoService endividamentoService;
    private final VincularTecnicoAoClubeUseCase vincularUseCase;
    private final DiretoriaProperties props;

    public ClubesDisponiveisUseCase(ClubeJpaRepository clubeRepository, TemporadaJpaRepository temporadaRepository,
                                    ClubeDoUsuarioService clubeDoUsuarioService, PosDemissaoService posDemissao,
                                    HistoricoResultadosService resultados, EndividamentoService endividamentoService,
                                    VincularTecnicoAoClubeUseCase vincularUseCase, DiretoriaProperties props) {
        this.clubeRepository = clubeRepository;
        this.temporadaRepository = temporadaRepository;
        this.clubeDoUsuarioService = clubeDoUsuarioService;
        this.posDemissao = posDemissao;
        this.resultados = resultados;
        this.endividamentoService = endividamentoService;
        this.vincularUseCase = vincularUseCase;
        this.props = props;
    }

    /** Lista vazia quando o tecnico nao tem demissao pendente. */
    @Transactional(readOnly = true)
    public List<ClubeDisponivelResponseDTO> listarParaUsuario() {
        Long tecnicoId = tecnicoAutenticado();
        if (posDemissao.pendente(tecnicoId).isEmpty()) {
            return List.of();
        }
        return opcoes(tecnicoId);
    }

    @Transactional
    public void escolherParaUsuario(Long clubeId) {
        Long tecnicoId = tecnicoAutenticado();
        if (posDemissao.pendente(tecnicoId).isEmpty()) {
            throw new DadosInvalidosException("Não há demissão pendente: a escolha de novo clube não está liberada");
        }
        if (clubeDoUsuarioService.obterClubeDoUsuarioAutenticado().isPresent()) {
            throw new DadosInvalidosException("O técnico já está vinculado a um clube");
        }
        boolean oferecido = opcoes(tecnicoId).stream().anyMatch(o -> o.clubeId().equals(clubeId));
        if (!oferecido) {
            throw new DadosInvalidosException("O clube escolhido não está entre as opções oferecidas pela diretoria");
        }
        vincularUseCase.vincular(new VinculoTecnicoClubeRequestDTO(clubeId, tecnicoId));
    }

    private Long tecnicoAutenticado() {
        return clubeDoUsuarioService.obterTecnicoIdAutenticado()
                .orElseThrow(() -> new DadosInvalidosException("Técnico autenticado não identificado"));
    }

    private List<ClubeDisponivelResponseDTO> opcoes(Long tecnicoId) {
        Long temporadaId = temporadaRepository
                .findFirstByEstadoOrderByAnoDesc(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO)
                .map(TemporadaEntity::getId).orElse(null);
        Set<Long> vetados = posDemissao.clubesVetados(tecnicoId, temporadaId);
        int limiteDerrotas = props.getDerrotasSeguidas();
        List<Candidato> livres = clubeRepository.findAll().stream()
                .filter(c -> c.getTecnico() == null && !c.isEhSelecao() && !vetados.contains(c.getId()))
                .map(c -> avaliar(c, limiteDerrotas))
                .toList();
        List<Candidato> emCrise = livres.stream().filter(Candidato::emCrise).toList();
        List<Candidato> escolhidos = emCrise.isEmpty() ? livres : emCrise;
        return escolhidos.stream()
                .sorted(Comparator.<Candidato>comparingDouble(c -> -c.endividamento().percentualDoLimiteUsado())
                        .thenComparing(c -> -c.derrotas())
                        .thenComparing(c -> c.clube().getId()))
                .limit(props.getMaxOpcoesClube())
                .map(c -> toDto(c, !emCrise.isEmpty()))
                .toList();
    }

    private Candidato avaliar(ClubeEntity clube, int limiteDerrotas) {
        int derrotas = resultados.derrotasSeguidas(clube.getId(), limiteDerrotas);
        Endividamento e = endividamentoService.calcular(clube);
        boolean financasRuins = "ALTO".equals(e.risco()) || "CRITICO".equals(e.risco());
        return new Candidato(clube, derrotas, e, derrotas >= limiteDerrotas || financasRuins);
    }

    private ClubeDisponivelResponseDTO toDto(Candidato c, boolean filtradoPorCrise) {
        String motivo = !filtradoPorCrise ? "LIVRE"
                : c.derrotas() >= props.getDerrotasSeguidas() ? "DERROTAS_SEGUIDAS" : "FINANCAS";
        return new ClubeDisponivelResponseDTO(c.clube().getId(), c.clube().getNome(), c.clube().getEstado(),
                c.clube().getPais(), c.derrotas(), c.endividamento().risco(), c.endividamento().divida(), motivo);
    }
}