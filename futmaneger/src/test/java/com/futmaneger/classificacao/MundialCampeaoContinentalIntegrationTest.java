package com.futmaneger.classificacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.application.dto.CadastrarVinculoClassificacaoRequestDTO;
import com.futmaneger.application.exception.CampeonatoNaoRealizadoException;
import com.futmaneger.application.usecase.classificacao.GerenciarVinculoClassificacaoUseCase;
import com.futmaneger.application.usecase.temporada.AdicionarCampeonatoNaTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.FinalizarTemporadaUseCase;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.CriterioClassificacao;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.SentidoClassificacao;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_mundial;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class MundialCampeaoContinentalIntegrationTest {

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
    private GerenciarVinculoClassificacaoUseCase vinculoUseCase;
    @Autowired
    private FinalizarTemporadaUseCase finalizarTemporadaUseCase;
    @Autowired
    private AdicionarCampeonatoNaTemporadaUseCase adicionarCampeonatoUseCase;

    @Test
    void mundialRecebeCampeoesContinentaisEFalhaQuandoInsuficiente() {
        ClubeEntity campeaoLiberta = clubeRepository.save(new ClubeEntity("Campeao Liberta", "SP", "Brasil"));
        ClubeEntity campeaoChampions = clubeRepository.save(new ClubeEntity("Campeao Champions", "Madrid", "Espanha"));

        CampeonatoEntity libertadores = criarCampeonato("Libertadores", AbrangenciaCampeonato.CONTINENTAL, 2);
        CampeonatoEntity champions = criarCampeonato("Champions", AbrangenciaCampeonato.CONTINENTAL, 2);
        CampeonatoEntity mundial = criarCampeonato("Mundial", AbrangenciaCampeonato.MUNDIAL, 2);

        vinculoUseCase.cadastrar(new CadastrarVinculoClassificacaoRequestDTO(
                libertadores.getId(), mundial.getId(), 1,
                SentidoClassificacao.ACESSO, CriterioClassificacao.CAMPEAO, null));
        vinculoUseCase.cadastrar(new CadastrarVinculoClassificacaoRequestDTO(
                champions.getId(), mundial.getId(), 1,
                SentidoClassificacao.ACESSO, CriterioClassificacao.CAMPEAO, null));

        TemporadaEntity t2026 = novaTemporada(2026);
        adicionarEdicaoCampea(t2026, libertadores, campeaoLiberta);
        adicionarEdicaoCampea(t2026, champions, campeaoChampions);
        t2026 = temporadaRepository.save(t2026);

        finalizarTemporadaUseCase.executar(t2026.getId());

        TemporadaEntity t2027 = temporadaRepository.save(novaTemporada(2027));
        adicionarCampeonatoUseCase.executar(t2027.getId(), mundial.getId());

        EdicaoCampeonatoEntity edicaoMundial = edicaoRepository
                .findByTemporadaIdAndCampeonatoId(t2027.getId(), mundial.getId())
                .orElseThrow();
        List<ClubeParticipanteEntity> participantes = participanteRepository.findByEdicao(edicaoMundial);

        assertThat(participantes).extracting(p -> p.getClube().getNome())
                .containsExactlyInAnyOrder("Campeao Liberta", "Campeao Champions");

        TemporadaEntity t2028 = temporadaRepository.save(novaTemporada(2028));
        assertThatThrownBy(() -> adicionarCampeonatoUseCase.executar(t2028.getId(), mundial.getId()))
                .isInstanceOf(CampeonatoNaoRealizadoException.class);
    }

    private CampeonatoEntity criarCampeonato(String nome, AbrangenciaCampeonato abrangencia, int quantidade) {
        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome(nome);
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(abrangencia);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        campeonato.setQuantidadeClubes(quantidade);
        return campeonatoRepository.save(campeonato);
    }

    private TemporadaEntity novaTemporada(int ano) {
        TemporadaEntity temporada = new TemporadaEntity();
        temporada.setAno(ano);
        temporada.setNome("Temporada " + ano);
        temporada.setEstado(TemporadaEntity.EstadoTemporada.AGUARDANDO_INICIO);
        return temporada;
    }

    private void adicionarEdicaoCampea(TemporadaEntity temporada, CampeonatoEntity campeonato, ClubeEntity campeao) {
        EdicaoCampeonatoEntity edicao = new EdicaoCampeonatoEntity(campeonato, temporada);
        edicao.setEmAndamento(false);
        edicao.setCampeao(campeao);
        temporada.adicionarEdicao(edicao);
    }
}
