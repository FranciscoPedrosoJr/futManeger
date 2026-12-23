package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.ConfiancaTecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.ConfiancaTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.HistoricoConfiancaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_confianca;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "futmaneger.diretoria.confianca-inicial=20",
        "futmaneger.diretoria.limite-aviso=15",
        "futmaneger.diretoria.limite-ultimato=8",
        "futmaneger.diretoria.piso-carencia=10",
        "futmaneger.diretoria.carencia-jogos=1",
        "futmaneger.diretoria.diferenca-goleada=3",
        "futmaneger.diretoria.impacto-goleada=-6"
})
@Transactional
class ConfiancaIntegrationTest {

    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private ConfiancaTecnicoRepository confiancaRepository;
    @Autowired private HistoricoConfiancaRepository historicoRepository;
    @Autowired private ApplicationEventPublisher publisher;

    private ClubeEntity clube;
    private ClubeEntity adversario;
    private TecnicoEntity tecnico;

    @BeforeEach
    void preparar() {
        tecnico = tecnicoRepository.save(new TecnicoEntity(null, "Tec", "tec-conf@teste.com", "x"));
        clube = novoClube("Clube Conf");
        adversario = novoClube("Adversario Conf");
        clube.setTecnico(tecnico);
        clubeRepository.save(clube);
        publisher.publishEvent(new TecnicoVinculadoEvent(tecnico.getId(), clube.getId()));
    }

    private ClubeEntity novoClube(String nome) {
        ClubeEntity c = new ClubeEntity(nome, "SP", "Brasil");
        c.setSaldo(BigDecimal.ZERO);
        return clubeRepository.save(c);
    }

    private void goleadaSofrida(long partidaId) {
        publisher.publishEvent(new PartidaFinalizadaEvent(partidaId, false, 1L,
                clube.getId(), adversario.getId(), 0, 5));
    }

    private ConfiancaTecnicoEntity confianca() {
        return confiancaRepository.findByTecnicoIdAndClubeId(tecnico.getId(), clube.getId()).orElseThrow();
    }

    @Test
    void vinculoCriaConfiancaInicial() {
        assertThat(confianca().getValor()).isEqualTo(20);
    }

    @Test
    void mesmoFatoReprocessadoNaoAplicaImpactoDuasVezes() {
        goleadaSofrida(100);
        goleadaSofrida(100);

        assertThat(confianca().getValor()).isEqualTo(14);
        assertThat(historicoRepository.findByTecnicoIdAndClubeIdOrderByIdDesc(tecnico.getId(), clube.getId()))
                .hasSize(1);
    }

    @Test
    void carenciaImpedeQuedaAbaixoDoPiso() {
        goleadaSofrida(101); // jogo 1, em carencia: 20 -> 14
        goleadaSofrida(102); // jogo 2, fora da carencia: 14 -> 8
        assertThat(confianca().getValor()).isEqualTo(8);

        TecnicoEntity outro = tecnicoRepository.save(new TecnicoEntity(null, "Novo", "novo-conf@teste.com", "x"));
        ClubeEntity c2 = novoClube("Clube Carencia");
        c2.setTecnico(outro);
        clubeRepository.save(c2);
        publisher.publishEvent(new TecnicoVinculadoEvent(outro.getId(), c2.getId()));
        for (long id = 200; id < 203; id++) {
            publisher.publishEvent(new PartidaFinalizadaEvent(id, false, 1L, c2.getId(), adversario.getId(), 0, 5));
            if (id == 200) {
                assertThat(confiancaRepository.findByTecnicoIdAndClubeId(outro.getId(), c2.getId())
                        .orElseThrow().getValor()).isEqualTo(14);
            }
        }
    }

    @Test
    void confiancaZeradaDemiteOTecnico() {
        goleadaSofrida(301);
        goleadaSofrida(302);
        goleadaSofrida(303);
        assertThat(confianca().getValor()).isEqualTo(2);
        assertThat(clubeRepository.findById(clube.getId()).orElseThrow().getTecnico()).isNotNull();

        goleadaSofrida(304);

        assertThat(confianca().getValor()).isZero();
        assertThat(clubeRepository.findById(clube.getId()).orElseThrow().getTecnico()).isNull();

        goleadaSofrida(305); // clube sem tecnico: ignorado
        assertThat(confianca().getValor()).isZero();
    }
}