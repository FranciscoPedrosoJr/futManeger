package com.futmaneger.financeiro;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.dto.ExtratoClubeResponseDTO;
import com.futmaneger.application.dto.PainelFinanceiroClubeResponseDTO;
import com.futmaneger.application.usecase.financeiro.BilheteriaService;
import com.futmaneger.application.usecase.financeiro.ConsultarExtratoUseCase;
import com.futmaneger.application.usecase.financeiro.ConsultarPainelFinanceiroUseCase;
import com.futmaneger.application.usecase.financeiro.ReceitaInstitucionalService;
import com.futmaneger.application.usecase.financeiro.SalarioService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.CategoriaTransacao;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TemporadaEntity;
import com.futmaneger.infrastructure.persistence.entity.TransacaoFinanceiraEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TemporadaJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TransacaoFinanceiraRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_painel;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class PainelFinanceiroIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private JogadorRepository jogadorRepository;
    @Autowired
    private TemporadaJpaRepository temporadaRepository;
    @Autowired
    private TransacaoFinanceiraRepository transacaoRepository;
    @Autowired
    private ReceitaInstitucionalService receitaService;
    @Autowired
    private SalarioService salarioService;
    @Autowired
    private BilheteriaService bilheteriaService;
    @Autowired
    private ConsultarPainelFinanceiroUseCase painel;
    @Autowired
    private ConsultarExtratoUseCase extrato;

    @Test
    void receitaInstitucionalCreditaCotaTvEPatrocinio() {
        ClubeEntity clube = clube("Sem Usuario");
        elenco(clube, 10, new BigDecimal("1000000"));

        receitaService.creditar(clube);

        ExtratoClubeResponseDTO ex = extrato.executar(clube.getId());
        assertThat(ex.transacoes()).extracting(t -> t.categoria())
                .containsExactlyInAnyOrder(CategoriaTransacao.COTA_TV, CategoriaTransacao.PATROCINIO);
        // 10M de elenco: 1,1% + 0,8%
        assertThat(clubeRepository.findById(clube.getId()).orElseThrow().getSaldo()).isEqualByComparingTo("190000");
    }

    @Test
    void clubeSemTecnicoUsaPrecoPadraoDeIngresso() {
        ClubeEntity mandante = clube("Mandante IA");
        ClubeEntity visitante = clube("Visitante IA");
        elenco(mandante, 80, new BigDecimal("1000"));
        elenco(visitante, 80, new BigDecimal("1000"));

        assertThat(bilheteriaService.usaPrecoPadrao(mandante)).isTrue();
        bilheteriaService.registrarBilheteria(mandante, visitante);

        assertThat(clubeRepository.findById(mandante.getId()).orElseThrow().getSaldo()).isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    void transacaoGuardaTemporadaEDataDoJogo() {
        TemporadaEntity temporada = new TemporadaEntity();
        temporada.setAno(2999);
        temporada.setNome("Temporada 2999");
        temporada.setEstado(TemporadaEntity.EstadoTemporada.EM_ANDAMENTO);
        temporada.setDataAtual(LocalDate.of(2999, 3, 10));
        temporada = temporadaRepository.save(temporada);
        ClubeEntity clube = clube("Com Contexto");
        elenco(clube, 5, new BigDecimal("1000000"));

        receitaService.creditar(clube);

        TransacaoFinanceiraEntity t = transacaoRepository.findByClubeIdOrderByDataAsc(clube.getId()).get(0);
        assertThat(t.getTemporadaId()).isEqualTo(temporada.getId());
        assertThat(t.getDataJogo()).isEqualTo(LocalDate.of(2999, 3, 10));
    }

    @Test
    void painelAgregaHistoricoElencoEEndividamento() {
        ClubeEntity clube = clube("Painel");
        elenco(clube, 10, new BigDecimal("1000000"));
        receitaService.creditar(clube);
        salarioService.cobrarSalarios(clube);

        PainelFinanceiroClubeResponseDTO dto = painel.executar(clube.getId(), 50, 12);

        assertThat(dto.resumoGeral().quantidade()).isEqualTo(3);
        assertThat(dto.resumoGeral().totalReceitas()).isEqualByComparingTo("190000");
        assertThat(dto.resumoGeral().totalDespesas()).isEqualByComparingTo("200000");
        assertThat(dto.resumoGeral().resultado()).isEqualByComparingTo("-10000");
        assertThat(dto.clube().saldoAtual()).isEqualByComparingTo("-10000");
        assertThat(dto.clube().saldoAntesDosRegistros()).isEqualByComparingTo("0");
        assertThat(dto.porCategoria()).hasSize(3);
        assertThat(dto.evolucaoMensal()).hasSize(1);
        assertThat(dto.evolucaoMensal().get(0).saldoAcumulado()).isEqualByComparingTo("-10000");
        assertThat(dto.ultimasTransacoes()).hasSize(3);
        assertThat(dto.ultimasTransacoes().get(0).saldoApos()).isEqualByComparingTo("-10000");
        assertThat(dto.elenco().quantidade()).isEqualTo(10);
        assertThat(dto.elenco().folhaPorCiclo()).isEqualByComparingTo("200000");
        assertThat(dto.endividamento().divida()).isEqualByComparingTo("10000");
        assertThat(dto.endividamento().limite()).isEqualByComparingTo("3500000");
        assertThat(dto.endividamento().risco()).isEqualTo("BAIXO");
        assertThat(dto.projecao().disponivel()).isFalse();
        assertThat(dto.projecao().cicloPadrao().resultadoEstimado()).isEqualByComparingTo("-10000");
    }

    private ClubeEntity clube(String nome) {
        ClubeEntity c = new ClubeEntity(nome, "SP", "Brasil");
        c.setSaldo(BigDecimal.ZERO);
        return clubeRepository.save(c);
    }

    private void elenco(ClubeEntity clube, int quantidade, BigDecimal valor) {
        for (int i = 0; i < quantidade; i++) {
            Jogador j = new Jogador("P" + i + "-" + clube.getId(), "MEIO_CAMPO", 70, false, false, clube);
            j.setValorMercado(valor);
            jogadorRepository.save(j);
        }
    }
}
