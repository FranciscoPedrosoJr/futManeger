package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.infrastructure.config.DiretoriaProperties;
import com.futmaneger.infrastructure.persistence.entity.AlvoMeta;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(classes = DiretoriaPropertiesTest.Config.class)
@TestPropertySource(properties = {
        "futmaneger.diretoria.alvos-pontos-corridos=TITULO,TITULO,TOP_4,MEIO_TABELA",
        "futmaneger.diretoria.alvos-mata-mata=TITULO,SEMIFINAL,SEMIFINAL,QUARTAS"
})
class DiretoriaPropertiesTest {

    @Configuration
    @EnableConfigurationProperties(DiretoriaProperties.class)
    static class Config {
    }

    @Autowired
    private DiretoriaProperties props;

    @Test
    void alvosPorFaixaVemDaConfiguracao() {
        assertThat(props.getAlvosPontosCorridos())
                .containsExactly(AlvoMeta.TITULO, AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA);
        assertThat(props.getAlvosMataMata())
                .containsExactly(AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.SEMIFINAL, AlvoMeta.QUARTAS);
    }

    @Test
    void padroesMantemOComportamentoOriginal() {
        DiretoriaProperties padrao = new DiretoriaProperties();

        assertThat(padrao.getAlvosPontosCorridos())
                .containsExactly(AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA, AlvoMeta.EVITAR_ZONA_BAIXA);
        assertThat(padrao.getAlvosMataMata())
                .containsExactly(AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.QUARTAS, AlvoMeta.PRIMEIRA_FASE);
    }

    @Test
    void recusaQuantidadeOuTipoDeAlvoInvalido() {
        DiretoriaProperties p = new DiretoriaProperties();

        assertThatThrownBy(() -> p.setAlvosPontosCorridos(List.of(AlvoMeta.TITULO)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> p.setAlvosPontosCorridos(
                List.of(AlvoMeta.TITULO, AlvoMeta.SEMIFINAL, AlvoMeta.TOP_4, AlvoMeta.MEIO_TABELA)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> p.setAlvosMataMata(
                List.of(AlvoMeta.TITULO, AlvoMeta.TOP_4, AlvoMeta.QUARTAS, AlvoMeta.PRIMEIRA_FASE)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}