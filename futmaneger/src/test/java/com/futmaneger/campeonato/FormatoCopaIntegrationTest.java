package com.futmaneger.campeonato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.dto.CriarCampeonatoRequestDTO;
import com.futmaneger.application.dto.CriarTemporadaRequestDTO;
import com.futmaneger.application.dto.GerarRodadasRequestDTO;
import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.campeonato.CorrigirCopasLegadasService;
import com.futmaneger.application.usecase.campeonato.CriarCampeonatoUseCase;
import com.futmaneger.application.usecase.rodadas.GerarRodadasUseCase;
import com.futmaneger.application.usecase.temporada.AdicionarCampeonatoNaTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.CriarTemporadaUseCase;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ParticipanteFaseRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_formato_copa;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class FormatoCopaIntegrationTest {

    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private CampeonatoRepository campeonatoRepository;
    @Autowired private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired private FaseCampeonatoRepository faseRepository;
    @Autowired private PartidaRepository partidaRepository;
    @Autowired private PartidaMataMataRepository partidaMataMataRepository;
    @Autowired private ParticipanteFaseRepository participanteFaseRepository;
    @Autowired private CriarCampeonatoUseCase criarCampeonato;
    @Autowired private CriarTemporadaUseCase criarTemporada;
    @Autowired private AdicionarCampeonatoNaTemporadaUseCase adicionarCampeonato;
    @Autowired private GerarRodadasUseCase gerarRodadas;
    @Autowired private CorrigirCopasLegadasService corrigirCopasLegadas;

    @Test
    void copaNuncaPodeSerCriadaComoPontosCorridos() {
        List<Long> clubes = criarClubes(4).stream().map(ClubeEntity::getId).toList();
        CriarCampeonatoRequestDTO request = new CriarCampeonatoRequestDTO(
                "Copa Invalida", "Brasil", null, AbrangenciaCampeonato.COPA_NACIONAL,
                null, null, 2, 8, clubes, CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);

        assertThatThrownBy(() -> criarCampeonato.executar(request))
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("MATA_MATA");
    }

    @Test
    void copaComQuarentaClubesCriaPreliminarEEntradaDireta() {
        List<Long> clubes = criarClubes(40).stream().map(ClubeEntity::getId).toList();
        var resposta = criarCampeonato.executar(new CriarCampeonatoRequestDTO(
                "Copa de 40", "Brasil", null, AbrangenciaCampeonato.COPA_NACIONAL,
                null, null, 4, 11, clubes, null));
        CampeonatoEntity copa = campeonatoRepository.findById(resposta.id()).orElseThrow();

        assertThat(copa.getTipo()).isEqualTo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        assertThat(faseRepository.findByCampeonatoOrderByOrdem(copa))
                .extracting(f -> f.getNome())
                .containsExactly("Fase preliminar", "16 avos de final", "Oitavas de final",
                        "Quartas de final", "Semifinal", "Final");
    }

    @Test
    void migracaoSubstituiRodadasDeCopaLegadaSemResultados() {
        List<ClubeEntity> clubes = criarClubes(6);
        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Legada");
        copa.setPais("Brasil");
        copa.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        copa.setTipo(CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);
        copa.setQuantidadeClubes(6);
        copa = campeonatoRepository.save(copa);

        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2090)).id();
        Long edicaoId = adicionarCampeonato.executar(temporadaId, copa.getId(),
                clubes.stream().map(ClubeEntity::getId).toList()).campeonatos().get(0).edicaoId();
        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoId));
        copa.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        campeonatoRepository.save(copa);
        var edicaoAntes = edicaoRepository.findById(edicaoId).orElseThrow();
        assertThat(partidaRepository.findByEdicao(edicaoAntes)).hasSize(30);

        assertThat(corrigirCopasLegadas.executar()).isEqualTo(1);

        CampeonatoEntity corrigida = campeonatoRepository.findById(copa.getId()).orElseThrow();
        var edicao = edicaoRepository.findById(edicaoId).orElseThrow();
        assertThat(corrigida.getTipo()).isEqualTo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        assertThat(faseRepository.findByCampeonatoOrderByOrdem(corrigida)).hasSize(3);
        assertThat(partidaRepository.findByEdicao(edicao)).isEmpty();
        assertThat(partidaMataMataRepository.findByEdicaoId(edicaoId)).hasSize(2);
        assertThat(participanteFaseRepository.findByEdicao(edicao)).hasSize(6);
    }

    private List<ClubeEntity> criarClubes(int quantidade) {
        List<ClubeEntity> clubes = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            clubes.add(clubeRepository.save(new ClubeEntity("Clube Copa " + i, "SP", "Brasil")));
        }
        return clubes;
    }
}
