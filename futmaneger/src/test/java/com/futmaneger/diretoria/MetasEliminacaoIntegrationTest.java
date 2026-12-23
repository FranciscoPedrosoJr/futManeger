package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.evento.EdicaoEncerradaEvent;
import com.futmaneger.application.evento.ParticipanteEliminadoEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.application.evento.TemporadaIniciadaEvent;
import com.futmaneger.application.usecase.rodadas.GerarMataMataConfiguravelUseCase;
import com.futmaneger.application.usecase.rodadas.GerarRodadasMataMataUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeParticipanteEntity;
import com.futmaneger.infrastructure.persistence.entity.EdicaoCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FaseCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.FormatoFase;
import com.futmaneger.infrastructure.persistence.entity.GrupoEntity;
import com.futmaneger.infrastructure.persistence.entity.MetaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ParticipanteFaseEntity;
import com.futmaneger.infrastructure.persistence.entity.PartidaMataMataEntity;
import com.futmaneger.infrastructure.persistence.entity.StatusMeta;
import com.futmaneger.infrastructure.persistence.entity.TabelaCampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeParticipanteRepository;
import com.futmaneger.infrastructure.persistence.jpa.ConfiancaTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.FaseCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.GrupoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MetaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ParticipanteFaseRepository;
import com.futmaneger.infrastructure.persistence.jpa.PartidaMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.TabelaCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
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
        "spring.datasource.url=jdbc:h2:mem:testdb_metas_eliminacao;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class MetasEliminacaoIntegrationTest {

    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private JogadorRepository jogadorRepository;
    @Autowired private CampeonatoRepository campeonatoRepository;
    @Autowired private TemporadaJpaRepository temporadaRepository;
    @Autowired private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired private ClubeParticipanteRepository participanteRepository;
    @Autowired private FaseCampeonatoRepository faseRepository;
    @Autowired private ParticipanteFaseRepository participanteFaseRepository;
    @Autowired private PartidaMataMataRepository mataMataRepository;
    @Autowired private GrupoRepository grupoRepository;
    @Autowired private TabelaCampeonatoRepository tabelaRepository;
    @Autowired private MetaCampeonatoRepository metaRepository;
    @Autowired private ConfiancaTecnicoRepository confiancaRepository;
    @Autowired private GerarMataMataConfiguravelUseCase configuravel;
    @Autowired private GerarRodadasMataMataUseCase legado;
    @Autowired private ApplicationEventPublisher publisher;

    private TemporadaEntity temporada;
    private int sequencia;

    @BeforeEach
    void criarTemporada() {
        temporada = new TemporadaEntity();
        temporada.setAno(2997);
        temporada.setNome("Temporada 2997");
        temporada.setEstado(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO);
        temporada.setDataAtual(LocalDate.of(2997, 1, 10));
        temporada = temporadaRepository.save(temporada);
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

    private ClubeEntity comTecnico(ClubeEntity clube) {
        TecnicoEntity t = tecnicoRepository.save(
                new TecnicoEntity(null, "Tec " + clube.getNome(), "elim" + (++sequencia) + "@teste.com", "x"));
        clube.setTecnico(t);
        clube = clubeRepository.save(clube);
        publisher.publishEvent(new TecnicoVinculadoEvent(t.getId(), clube.getId()));
        return clube;
    }

    private EdicaoCampeonatoEntity edicao(String nome, int quantidade, List<ClubeEntity> clubes) {
        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome(nome);
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        campeonato.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        campeonato.setQuantidadeClubes(quantidade);
        campeonato = campeonatoRepository.save(campeonato);
        EdicaoCampeonatoEntity edicao = new EdicaoCampeonatoEntity(campeonato, temporada);
        temporada.adicionarEdicao(edicao);
        edicao = edicaoRepository.save(edicao);
        for (ClubeEntity c : clubes) {
            ClubeParticipanteEntity p = new ClubeParticipanteEntity();
            p.setEdicao(edicao);
            p.setClube(c);
            participanteRepository.save(p);
        }
        return edicao;
    }

    private MetaCampeonatoEntity meta(ClubeEntity clube) {
        return metaRepository.findAll().stream().filter(m -> m.getClubeId().equals(clube.getId()))
                .findFirst().orElseThrow();
    }

    private int confianca(ClubeEntity clube) {
        return confiancaRepository.findByTecnicoIdAndClubeId(clube.getTecnico().getId(), clube.getId())
                .orElseThrow().getValor();
    }

    private PartidaMataMataEntity semifinal(EdicaoCampeonatoEntity edicao, ClubeEntity a, ClubeEntity b,
                                            int golsA, int golsB, int confronto) {
        PartidaMataMataEntity p = new PartidaMataMataEntity();
        p.setEdicao(edicao);
        p.setOrdemFase(1);
        p.setConfronto(confronto);
        p.setClubeMandante(a);
        p.setClubeVisitante(b);
        p.setGolsMandante(golsA);
        p.setGolsVisitante(golsB);
        p.setFinalizada(true);
        return mataMataRepository.save(p);
    }

    @Test
    void eliminacaoFechaAMetaSemEsperarOFimDaEdicaoENaoAplicaImpactoDuasVezes() {
        ClubeEntity forte = clube("Forte", 80);
        ClubeEntity fraco = clube("Fraco", 50);
        EdicaoCampeonatoEntity edicao = edicao("Copa Simples", 2, List.of(forte, fraco));
        fraco = comTecnico(fraco);
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        assertThat(meta(fraco).getAlvo()).isEqualTo(AlvoMeta.QUARTAS);

        publisher.publishEvent(new ParticipanteEliminadoEvent(edicao.getId(), fraco.getId()));

        assertThat(meta(fraco).getStatus()).isEqualTo(StatusMeta.FALHOU);
        assertThat(confianca(fraco)).isEqualTo(60 - 3 * 2);

        publisher.publishEvent(new EdicaoEncerradaEvent(edicao.getId(), forte.getId(), fraco.getId()));

        assertThat(confianca(fraco)).isEqualTo(60 - 3 * 2);
    }

    @Test
    void copaConfiguravelEliminaOsPerdedoresDaFaseConcluida() {
        ClubeEntity forte = clube("Forte", 80);
        ClubeEntity medio = clube("Medio", 70);
        ClubeEntity intermediario = clube("Intermediario", 60);
        ClubeEntity fraco = clube("Fraco", 50);
        EdicaoCampeonatoEntity edicao = edicao("Copa Configuravel", 4, List.of(forte, medio, intermediario, fraco));
        CampeonatoEntity campeonato = edicao.getCampeonato();
        faseRepository.save(new FaseCampeonatoEntity(campeonato, 1, "Semifinal", FormatoFase.JOGO_UNICO));
        faseRepository.save(new FaseCampeonatoEntity(campeonato, 2, "Final", FormatoFase.JOGO_UNICO));
        for (ClubeEntity c : List.of(forte, medio, intermediario, fraco)) {
            participanteFaseRepository.save(new ParticipanteFaseEntity(edicao, c, 1));
        }
        forte = comTecnico(forte);
        fraco = comTecnico(fraco);
        intermediario = comTecnico(intermediario);
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        // Com duas fases, "chegar a semifinal" ja estaria garantido para quem entra nela.
        assertThat(meta(intermediario).getAlvo()).isEqualTo(AlvoMeta.PRIMEIRA_FASE);
        semifinal(edicao, forte, fraco, 2, 0, 1);
        semifinal(edicao, medio, intermediario, 1, 0, 2);

        configuravel.gerarProximaFase(edicao);

        assertThat(meta(fraco).getStatus()).isEqualTo(StatusMeta.FALHOU);
        assertThat(meta(intermediario).getStatus()).isEqualTo(StatusMeta.FALHOU);
        assertThat(meta(forte).getStatus()).isEqualTo(StatusMeta.EM_ANDAMENTO);
        assertThat(confianca(forte)).isEqualTo(60);
    }

    @Test
    void mataMataLegadoEliminaQuemNaoSaiDosGruposEOsPerdedoresDeCadaFase() {
        List<ClubeEntity> clubes = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            clubes.add(clube("Clube " + i, 80 - i * 5));
        }
        EdicaoCampeonatoEntity edicao = edicao("Copa Legada", 8, clubes);
        ClubeEntity segundoMaisForte = comTecnico(clubes.get(1));
        ClubeEntity maisFraco = comTecnico(clubes.get(7));
        publisher.publishEvent(new TemporadaIniciadaEvent(temporada.getId()));
        assertThat(meta(segundoMaisForte).getAlvo()).isEqualTo(AlvoMeta.SEMIFINAL);
        assertThat(meta(maisFraco).getAlvo()).isEqualTo(AlvoMeta.PRIMEIRA_FASE);

        legado.gerarRodadas(edicao);
        for (GrupoEntity grupo : grupoRepository.findByEdicao(edicao)) {
            List<ClubeEntity> doGrupo = grupo.getClubes().stream()
                    .sorted(Comparator.<ClubeEntity>comparingInt(c -> c.getId().equals(maisFraco.getId()) ? 1 : 0)
                            .thenComparing(ClubeEntity::getId))
                    .toList();
            int pontos = 12;
            for (ClubeEntity c : doGrupo) {
                TabelaCampeonatoEntity t = new TabelaCampeonatoEntity();
                t.setEdicao(edicao);
                t.setClube(c);
                t.setGrupo(grupo.getId());
                t.setPontos(pontos--);
                tabelaRepository.save(t);
            }
        }

        legado.gerarMataMata(edicao);

        assertThat(meta(maisFraco).getStatus()).isEqualTo(StatusMeta.FALHOU);
        assertThat(meta(segundoMaisForte).getStatus()).isEqualTo(StatusMeta.EM_ANDAMENTO);

        List<PartidaMataMataEntity> semifinais = mataMataRepository.findByEdicaoAndFase(
                edicao, PartidaMataMataEntity.FaseMataMata.SEMIFINAL);
        assertThat(semifinais).hasSize(2);
        for (PartidaMataMataEntity p : semifinais) {
            boolean clubeEhMandante = p.getMandante().getId().equals(segundoMaisForte.getId());
            // O clube perde a semifinal; na outra, vence o mandante.
            p.setGolsMandante(clubeEhMandante ? 0 : 1);
            p.setGolsVisitante(clubeEhMandante ? 1 : 0);
            p.setFinalizada(true);
            mataMataRepository.save(p);
        }

        legado.gerarProximaFase(edicao);

        // Perdeu a semifinal: a meta de chegar a ela esta cumprida.
        assertThat(meta(segundoMaisForte).getStatus()).isEqualTo(StatusMeta.CUMPRIDA);
        assertThat(confianca(segundoMaisForte)).isEqualTo(60 + 3 * 2);
    }
}
