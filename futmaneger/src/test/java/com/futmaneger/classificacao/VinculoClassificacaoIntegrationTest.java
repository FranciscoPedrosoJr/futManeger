package com.futmaneger.classificacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.dto.CadastrarVinculoClassificacaoRequestDTO;
import com.futmaneger.application.usecase.classificacao.GerenciarVinculoClassificacaoUseCase;
import com.futmaneger.application.usecase.temporada.AdicionarCampeonatoNaTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.FinalizarTemporadaUseCase;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.CriterioClassificacao;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.PreClassificadoEntity;
import com.futmaneger.infrastructure.persistence.entity.SentidoClassificacao;
import com.futmaneger.infrastructure.persistence.entity.TabelaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.PreClassificadoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class VinculoClassificacaoIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private CampeonatoRepository campeonatoRepository;
    @Autowired
    private TemporadaJpaRepository temporadaRepository;
    @Autowired
    private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired
    private ClubeParticipanteRepository participanteRepository;
    @Autowired
    private TabelaCampeonatoRepository tabelaRepository;
    @Autowired
    private PreClassificadoRepository preClassificadoRepository;
    @Autowired
    private GerenciarVinculoClassificacaoUseCase vinculoUseCase;
    @Autowired
    private FinalizarTemporadaUseCase finalizarTemporadaUseCase;
    @Autowired
    private AdicionarCampeonatoNaTemporadaUseCase adicionarCampeonatoUseCase;

    @Test
    void rebaixamentoGeraPreClassificadosEConsomeNaProximaTemporada() {
        ClubeEntity c1 = clubeRepository.save(new ClubeEntity("Clube 1", "SP", "Brasil"));
        ClubeEntity c2 = clubeRepository.save(new ClubeEntity("Clube 2", "SP", "Brasil"));
        ClubeEntity c3 = clubeRepository.save(new ClubeEntity("Clube 3", "SP", "Brasil"));
        ClubeEntity c4 = clubeRepository.save(new ClubeEntity("Clube 4", "SP", "Brasil"));

        CampeonatoEntity serieA = criarCampeonato("Serie A", 4);
        CampeonatoEntity serieB = criarCampeonato("Serie B", 2);

        vinculoUseCase.cadastrar(new CadastrarVinculoClassificacaoRequestDTO(
                serieA.getId(), serieB.getId(), 2,
                SentidoClassificacao.REBAIXAMENTO, CriterioClassificacao.PIORES, null));

        TemporadaEntity temporada2026 = novaTemporada(2026);
        EdicaoCampeonatoEntity edicaoA = new EdicaoCampeonatoEntity(serieA, temporada2026);
        edicaoA.setEmAndamento(false);
        temporada2026.adicionarEdicao(edicaoA);
        temporada2026 = temporadaRepository.save(temporada2026);
        edicaoA = temporada2026.getEdicoes().get(0);

        criarParticipantes(edicaoA, List.of(c1, c2, c3, c4));
        criarLinhaTabela(edicaoA, c1, 30);
        criarLinhaTabela(edicaoA, c2, 20);
        criarLinhaTabela(edicaoA, c3, 10);
        criarLinhaTabela(edicaoA, c4, 5);

        finalizarTemporadaUseCase.executar(temporada2026.getId());

        List<PreClassificadoEntity> pendentes =
                preClassificadoRepository.findByCampeonatoDestinoAndConsumidoFalse(serieB);

        assertThat(pendentes).hasSize(2);
        assertThat(pendentes).extracting(p -> p.getClube().getNome())
                .containsExactlyInAnyOrder("Clube 3", "Clube 4");

        TemporadaEntity temporada2027 = temporadaRepository.save(novaTemporada(2027));
        adicionarCampeonatoUseCase.executar(temporada2027.getId(), serieB.getId());

        EdicaoCampeonatoEntity edicaoB = edicaoRepository
                .findByTemporadaIdAndCampeonatoId(temporada2027.getId(), serieB.getId())
                .orElseThrow();

        List<ClubeParticipanteEntity> participantesB = participanteRepository.findByEdicao(edicaoB);
        assertThat(participantesB).hasSize(2);
        assertThat(participantesB).extracting(p -> p.getClube().getNome())
                .containsExactlyInAnyOrder("Clube 3", "Clube 4");

        assertThat(preClassificadoRepository.findByCampeonatoDestinoAndConsumidoFalse(serieB)).isEmpty();
    }

    private CampeonatoEntity criarCampeonato(String nome, int quantidadeClubes) {
        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome(nome);
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);
        campeonato.setQuantidadeClubes(quantidadeClubes);
        return campeonatoRepository.save(campeonato);
    }

    private TemporadaEntity novaTemporada(int ano) {
        TemporadaEntity temporada = new TemporadaEntity();
        temporada.setAno(ano);
        temporada.setNome("Temporada " + ano);
        temporada.setEstado(TemporadaEntity.EstadoTemporada.AGUARDANDO_INICIO);
        return temporada;
    }

    private void criarParticipantes(EdicaoCampeonatoEntity edicao, List<ClubeEntity> clubes) {
        for (ClubeEntity clube : clubes) {
            ClubeParticipanteEntity participante = new ClubeParticipanteEntity();
            participante.setEdicao(edicao);
            participante.setClube(clube);
            participanteRepository.save(participante);
        }
    }

    private void criarLinhaTabela(EdicaoCampeonatoEntity edicao, ClubeEntity clube, int pontos) {
        TabelaCampeonatoEntity linha = new TabelaCampeonatoEntity();
        linha.setEdicao(edicao);
        linha.setClube(clube);
        linha.setPontos(pontos);
        linha.setSaldoGols(pontos);
        linha.setGolsPro(pontos);
        tabelaRepository.save(linha);
    }
}
