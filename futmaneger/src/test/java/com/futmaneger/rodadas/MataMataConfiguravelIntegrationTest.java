package com.futmaneger.rodadas;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.usecase.campeonato.AtribuirFasesDeEntradaService;
import com.futmaneger.application.usecase.rodadas.GerarMataMataConfiguravelUseCase;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FormatoFase;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ParticipanteFaseRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_fases;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class MataMataConfiguravelIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private CampeonatoRepository campeonatoRepository;
    @Autowired
    private TemporadaJpaRepository temporadaRepository;
    @Autowired
    private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired
    private FaseCampeonatoRepository faseRepository;
    @Autowired
    private ParticipanteFaseRepository participanteFaseRepository;
    @Autowired
    private PartidaMataMataRepository partidaRepository;
    @Autowired
    private AtribuirFasesDeEntradaService atribuirFases;
    @Autowired
    private GerarMataMataConfiguravelUseCase gerarConfiguravel;

    @Test
    void geraFasesEscalonadasComFormatoPorFaseEAvancaPorAgregado() {
        ClubeEntity a = clubeRepository.save(new ClubeEntity("A", "SP", "Brasil"));
        ClubeEntity b = clubeRepository.save(new ClubeEntity("B", "SP", "Brasil"));
        ClubeEntity c = clubeRepository.save(new ClubeEntity("C", "SP", "Brasil"));
        ClubeEntity d = clubeRepository.save(new ClubeEntity("D", "SP", "Brasil"));

        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Configuravel");
        copa.setPais("Brasil");
        copa.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        copa.setQuantidadeClubes(4);
        copa = campeonatoRepository.save(copa);

        faseRepository.save(new FaseCampeonatoEntity(copa, 1, "Fase 1", FormatoFase.JOGO_UNICO));
        faseRepository.save(new FaseCampeonatoEntity(copa, 2, "Final", FormatoFase.IDA_E_VOLTA));

        TemporadaEntity temporada = new TemporadaEntity();
        temporada.setAno(2026);
        temporada.setNome("Temporada 2026");
        temporada.setEstado(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO);
        EdicaoCampeonatoEntity edicao = new EdicaoCampeonatoEntity(copa, temporada);
        temporada.adicionarEdicao(edicao);
        temporada = temporadaRepository.save(temporada);
        edicao = temporada.getEdicoes().get(0);

        atribuirFases.atribuir(edicao, List.of(a, b, c, d));

        assertThat(participanteFaseRepository.findByEdicaoAndOrdemEntrada(edicao, 1)).hasSize(4);
        assertThat(participanteFaseRepository.findByEdicaoAndOrdemEntrada(edicao, 2)).isEmpty();

        gerarConfiguravel.gerarPrimeiraFase(edicao);

        List<PartidaMataMataEntity> fase1 = partidaRepository.findByEdicaoAndOrdemFase(edicao, 1);
        assertThat(fase1).hasSize(2);
        assertThat(fase1).allMatch(p -> !p.isJogoDeVolta());

        assertThat(gerarConfiguravel.existeProximaFase(edicao)).isTrue();

        for (PartidaMataMataEntity partida : fase1) {
            partida.setGolsMandante(2);
            partida.setGolsVisitante(0);
            partida.setFinalizada(true);
        }
        partidaRepository.saveAll(fase1);

        gerarConfiguravel.gerarProximaFase(edicao);

        List<PartidaMataMataEntity> finalFase = partidaRepository.findByEdicaoAndOrdemFase(edicao, 2);
        assertThat(finalFase).hasSize(2);
        assertThat(finalFase).filteredOn(PartidaMataMataEntity::isJogoDeVolta).hasSize(1);

        List<String> finalistas = finalFase.stream()
                .filter(p -> !p.isJogoDeVolta())
                .flatMap(p -> List.of(p.getClubeA().getNome(), p.getClubeB().getNome()).stream())
                .toList();
        assertThat(finalistas).containsExactlyInAnyOrder("A", "C");

        assertThat(gerarConfiguravel.existeProximaFase(edicao)).isFalse();

        for (PartidaMataMataEntity partida : finalFase) {
            if (!partida.isJogoDeVolta()) {
                partida.setGolsMandante(3);
                partida.setGolsVisitante(0);
            } else {
                partida.setGolsMandante(0);
                partida.setGolsVisitante(1);
            }
            partida.setFinalizada(true);
        }
        partidaRepository.saveAll(finalFase);

        ClubeEntity campeao = gerarConfiguravel.campeao(edicao);
        assertThat(campeao.getNome()).isEqualTo("A");
    }
}
