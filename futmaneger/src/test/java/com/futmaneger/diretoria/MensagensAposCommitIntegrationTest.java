package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMensagemDiretoria;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.DemissaoTecnicoRepository;
import com.futmaneger.infrastructure.persistence.jpa.MensagemDiretoriaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Os demais testes rodam dentro de uma transacao revertida, entao os listeners AFTER_COMMIT nunca disparam.
 * Aqui cada fato roda em sua propria transacao confirmada, como na simulacao real.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_mensagens_commit;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "futmaneger.diretoria.confianca-inicial=20",
        "futmaneger.diretoria.limite-aviso=15",
        "futmaneger.diretoria.limite-ultimato=8",
        "futmaneger.diretoria.carencia-jogos=0",
        "futmaneger.diretoria.diferenca-goleada=3",
        "futmaneger.diretoria.impacto-goleada=-6"
})
class MensagensAposCommitIntegrationTest {

    @Autowired private TransactionTemplate tx;
    @Autowired private ApplicationEventPublisher publisher;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private MensagemDiretoriaRepository mensagemRepository;
    @Autowired private DemissaoTecnicoRepository demissaoRepository;

    @Test
    void avisoUltimatoEDemissaoChegamComoMensagensDepoisDoCommit() {
        TecnicoEntity tecnico = tecnicoRepository.save(
                new TecnicoEntity(null, "Tec Commit", "tec.commit@teste.com", "x"));
        ClubeEntity clube = new ClubeEntity("Clube Commit", "SP", "Brasil");
        clube.setSaldo(BigDecimal.ZERO);
        clube.setTecnico(tecnico);
        clube = clubeRepository.save(clube);
        ClubeEntity adversario = clubeRepository.save(new ClubeEntity("Adversario Commit", "SP", "Brasil"));
        final Long clubeId = clube.getId();
        final Long adversarioId = adversario.getId();

        tx.executeWithoutResult(s -> publisher.publishEvent(new TecnicoVinculadoEvent(tecnico.getId(), clubeId)));
        for (long partida = 1; partida <= 4; partida++) {
            final long id = partida;
            tx.executeWithoutResult(s -> publisher.publishEvent(
                    new PartidaFinalizadaEvent(id, false, 1L, clubeId, adversarioId, 0, 5)));
        }

        List<MensagemDiretoriaEntity> mensagens =
                mensagemRepository.findByTecnicoIdOrderByCriadaEmDescIdDesc(tecnico.getId());
        assertThat(mensagens).extracting(MensagemDiretoriaEntity::getTipo)
                .containsExactlyInAnyOrder(TipoMensagemDiretoria.AVISO, TipoMensagemDiretoria.ULTIMATO,
                        TipoMensagemDiretoria.DEMISSAO);
        MensagemDiretoriaEntity demissao = mensagens.stream()
                .filter(m -> m.getTipo() == TipoMensagemDiretoria.DEMISSAO).findFirst().orElseThrow();
        assertThat(demissao.getTexto()).startsWith("Diretoria do Clube Commit:");
        assertThat(demissao.getConfianca()).isZero();
        assertThat(clubeRepository.findById(clubeId).orElseThrow().getTecnico()).isNull();
        assertThat(demissaoRepository.findFirstByTecnicoIdAndPendenteTrueOrderByIdDesc(tecnico.getId())).isPresent();
    }
}
