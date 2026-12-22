package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.application.evento.TemporadaIniciadaEvent;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.ConfiancaTecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaGeralEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMetaGeral;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.infrastructure.persistence.jpa.MetaGeralRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import com.futmaneger.application.evento.TemporadaFinalizadaEvent;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TabelaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.ConfiancaTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_metas;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class MetasIntegrationTest {

    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private JogadorRepository jogadorRepository;
    @Autowired private CampeonatoRepository campeonatoRepository;
    @Autowired private TemporadaJpaRepository temporadaRepository;
    @Autowired private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired private ClubeParticipanteRepository participanteRepository;
    @Autowired private TabelaCampeonatoRepository tabelaRepository;
    @Autowired private MetaCampeonatoRepository metaRepository;
    @Autowired private ConfiancaTecnicoRepository confiancaRepository;
    @Autowired private ApplicationEventPublisher publisher;
    @Autowired private PartidaMataMataRepository mataMataRepository;
    @Autowired private MetaGeralRepository metaGeralRepository;
    @Autowired private TransacaoFinanceiraRepository transacaoRepository;

    private ClubeEntity forte;
    private ClubeEntity medio;
    private ClubeEntity intermediario;
    private ClubeEntity fraco;
    private TemporadaEntity temporada;
    private EdicaoCampeonatoEntity edicao;

    @BeforeEach
    void montarCampeonato() {
        forte = clube("Forte", 80);
        medio = clube("Medio", 70);
        intermediario = clube("Intermediario", 60);
        fraco = clube("Fraco", 50);

        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome("Liga Metas");
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS);
        campeonato.setQuantidadeClubes(4);
        campeonato = campeonatoRepository.save(campeonato);

        temporada = new TemporadaEntity();
        temporada.setAno(2998);
        temporada.setNome("Temporada 2998");
        temporada.setEstado(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO);
        temporada.setDataAtual(LocalDate.of(2998, 1, 10));
        edicao = new EdicaoCampeonatoEntity(campeonato, temporada);
        temporada.adicionarEdicao(edicao);
        temporada = temporadaRepository.save(temporada);
        edicao = edicaoRepository.save(temporada.getEdicoes().get(0));
        for (ClubeEntity c : List.of(forte, medio, intermediario, fraco)) {
            ClubeParticipanteEntity p = new ClubeParticipanteEntity();
            p.setEdicao(edicao);
            p.setClube(c);
            participanteRepository.save(p);
        }
    }

    private ClubeEntity clube(String nome, int forca) {
        ClubeEntity c = new ClubeEntity(nome, "SP", "Brasil");
        c.setSaldo(BigDecimal.ZERO);
        c = clubeRepository.save(c);
        for (int i = 0; i < 11; i++) {
            jogadorRepository.save(new Jogador(nome + i, "MEIO_CAMPO", forca, false, false, c));
        }
        return c;
    }

    private ClubeEntity comTecnico(ClubeEntity clube, String email) {
        TecnicoEntity t = tecnicoRepository.save(new TecnicoEntity(null, "Tec " + email, email, "x"));
        clube.setTecnico(t);
        clube = clubeRepository.save(clube);
        publisher.publishEvent(new TecnicoVinculadoEvent(t.getId(), clube.getId()));
        return clube;
    }

    private void tabela(ClubeEntity clube, int pontos) {
        TabelaCampeonatoEntity t = new TabelaCampeonatoEntity();
        t.setEdicao(edicao);
        t.setClube(clube);
        t.setPontos(pontos);
        tabelaRepository.save(t);
    }

    private MetaCampeonatoEntity metaDe(ClubeEntity clube) {
        List<MetaCampeonatoEntity> metas = metaRepository.findAll().stream()
                .filter(m -> m.getClubeId().equals(clube.getId())).toList();
        assertThat(metas).hasSize(1);
        return metas.get(0);
    }

    @Test
    void geraMetaRelativaAForcaSomenteParaClubeComTecnico() {
        forte = comTecnico(forte, "forte@metas.com");
        fraco = comTecnico(fraco, "fraco@metas.com");

        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));

        assertThat(metaRepository.findAll()).hasSize(2);
        MetaCampeonatoEntity metaForte = metaDe(forte);
        assertThat(metaForte.getAlvo()).isEqualTo(AlvoMeta.TITULO);
        assertThat(metaForte.getPosicaoForca()).isEqualTo(1);
        assertThat(metaForte.getTamanhoCampo()).isEqualTo(4);
        assertThat(metaForte.getForcaMedia()).isEqualTo(80.0);
        assertThat(metaForte.getPeso()).isEqualTo(3);
        assertThat(metaDe(fraco).getAlvo()).isEqualTo(AlvoMeta.EVITAR_ZONA_BAIXA);
    }

    @Test
    void naoDuplicaMetasAoReprocessarOInicioDaTemporada() {
        forte = comTecnico(forte, "forte2@metas.com");

        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));

        assertThat(metaRepository.findAll()).hasSize(1);
    }

    @Test
    void metaDeTituloFalhaQuandoOutroClubeECampeaoEReduzConfianca() {
        forte = comTecnico(forte, "forte3@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        tabela(medio, 10);
        tabela(forte, 8);
        tabela(intermediario, 5);
        tabela(fraco, 1);

        publisher.publishEvent(new EdicaoEncerradaEvent(edicao.getId(), medio.getId(), forte.getId()));

        assertThat(metaDe(forte).getStatus()).isEqualTo(StatusMeta.FALHOU);
        ConfiancaTecnicoEntity confianca = confiancaRepository
                .findByTecnicoIdAndClubeId(forte.getTecnico().getId(), forte.getId()).orElseThrow();
        assertThat(confianca.getValor()).isEqualTo(60 - 3 * 3);
    }

    @Test
    void metaDeEvitarZonaBaixaECumpridaNaPenultimaPosicao() {
        fraco = comTecnico(fraco, "fraco2@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        tabela(forte, 10);
        tabela(medio, 8);
        tabela(fraco, 5);
        tabela(intermediario, 1);

        publisher.publishEvent(new EdicaoEncerradaEvent(edicao.getId(), forte.getId(), medio.getId()));

        assertThat(metaDe(fraco).getStatus()).isEqualTo(StatusMeta.CUMPRIDA);
        ConfiancaTecnicoEntity confianca = confiancaRepository
                .findByTecnicoIdAndClubeId(fraco.getTecnico().getId(), fraco.getId()).orElseThrow();
        assertThat(confianca.getValor()).isEqualTo(60 + 3 * 3);
    }

    @Test
    void trocaDeClubeCancelaMetasAntigasEGeraNovas() {
        forte = comTecnico(forte, "forte4@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        TecnicoEntity tecnico = forte.getTecnico();
        MetaCampeonatoEntity antiga = metaDe(forte);

        forte.setTecnico(null);
        clubeRepository.save(forte);
        intermediario.setTecnico(tecnico);
        clubeRepository.save(intermediario);
        publisher.publishEvent(new TecnicoVinculadoEvent(tecnico.getId(), intermediario.getId()));

        assertThat(metaRepository.findById(antiga.getId()).orElseThrow().getStatus()).isEqualTo(StatusMeta.CANCELADA);
        MetaCampeonatoEntity nova = metaDe(intermediario);
        assertThat(nova.getStatus()).isEqualTo(StatusMeta.EM_ANDAMENTO);
        assertThat(nova.getPosicaoForca()).isEqualTo(3);
    }

    @Test
    void metaDePrimeiraFaseDoMataMataConsideraAParticipacaoNoMataMata() {
        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Metas");
        copa.setPais("Brasil");
        copa.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        copa.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        copa.setQuantidadeClubes(4);
        copa = campeonatoRepository.save(copa);
        EdicaoCampeonatoEntity edicaoCopa = new EdicaoCampeonatoEntity(copa, temporada);
        temporada.adicionarEdicao(edicaoCopa);
        edicaoCopa = edicaoRepository.save(edicaoCopa);
        for (ClubeEntity c : List.of(forte, medio, intermediario, fraco)) {
            ClubeParticipanteEntity p = new ClubeParticipanteEntity();
            p.setEdicao(edicaoCopa);
            p.setClube(c);
            participanteRepository.save(p);
        }
        fraco = comTecnico(fraco, "fraco3@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        final Long copaId = edicaoCopa.getId();
        MetaCampeonatoEntity meta = metaRepository.findAll().stream()
                .filter(m -> m.getEdicaoId().equals(copaId)).findFirst().orElseThrow();
        assertThat(meta.getAlvo()).isEqualTo(AlvoMeta.PRIMEIRA_FASE);

        PartidaMataMataEntity semi = new PartidaMataMataEntity();
        semi.setEdicao(edicaoCopa);
        semi.setFase(PartidaMataMataEntity.FaseMataMata.SEMIFINAL);
        semi.setClubeMandante(forte);
        semi.setClubeVisitante(fraco);
        semi.setFinalizada(true);
        mataMataRepository.save(semi);

        publisher.publishEvent(new EdicaoEncerradaEvent(copaId, forte.getId(), medio.getId()));

        assertThat(metaRepository.findById(meta.getId()).orElseThrow().getStatus()).isEqualTo(StatusMeta.CUMPRIDA);
    }

    private MetaGeralEntity metaGeralDe(ClubeEntity clube) {
        return metaGeralRepository.findAll().stream()
                .filter(m -> m.getClubeId().equals(clube.getId())).findFirst().orElseThrow();
    }

    @Test
    void metaGeralDeElencoParaClubeAbaixoDaMedianaEDeArrecadacaoParaOsDemais() {
        fraco = comTecnico(fraco, "fraco4@metas.com");
        forte = comTecnico(forte, "forte5@metas.com");

        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));

        MetaGeralEntity doFraco = metaGeralDe(fraco);
        assertThat(doFraco.getTipo()).isEqualTo(TipoMetaGeral.ELENCO);
        assertThat(doFraco.getValorBase()).isEqualByComparingTo("50.00");
        assertThat(doFraco.getValorAlvo()).isEqualByComparingTo("52.00");
        assertThat(metaGeralDe(forte).getTipo()).isEqualTo(TipoMetaGeral.ARRECADACAO);
    }

    @Test
    void metaGeralDeArrecadacaoECumpridaQuandoASomaDeReceitasSuperaOAlvo() {
        forte = comTecnico(forte, "forte6@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        TransacaoFinanceiraEntity receita = new TransacaoFinanceiraEntity();
        receita.setClubeId(forte.getId());
        receita.setTemporadaId(temporada.getId());
        receita.setValor(new BigDecimal("1000"));
        receita.setData(java.time.LocalDateTime.now());
        transacaoRepository.save(receita);

        publisher.publishEvent(new TemporadaFinalizadaEvent(temporada.getId()));

        assertThat(metaGeralDe(forte).getStatus()).isEqualTo(StatusMeta.CUMPRIDA);
        ConfiancaTecnicoEntity confianca = confiancaRepository
                .findByTecnicoIdAndClubeId(forte.getTecnico().getId(), forte.getId()).orElseThrow();
        assertThat(confianca.getValor()).isEqualTo(65);
    }

    @Test
    void metaGeralDeElencoFalhaQuandoAForcaNaoEvolui() {
        fraco = comTecnico(fraco, "fraco5@metas.com");
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));

        publisher.publishEvent(new TemporadaFinalizadaEvent(temporada.getId()));

        assertThat(metaGeralDe(fraco).getStatus()).isEqualTo(StatusMeta.FALHOU);
        ConfiancaTecnicoEntity confianca = confiancaRepository
                .findByTecnicoIdAndClubeId(fraco.getTecnico().getId(), fraco.getId()).orElseThrow();
        assertThat(confianca.getValor()).isEqualTo(55);
    }
}