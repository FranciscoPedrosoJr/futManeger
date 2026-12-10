package com.futmaneger.financeiro;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.usecase.financeiro.BilheteriaService;
import com.futmaneger.application.usecase.financeiro.PremiacaoService;
import com.futmaneger.application.usecase.financeiro.SalarioService;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_receitas;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class ReceitasDespesasIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private TecnicoJpaRepository tecnicoRepository;
    @Autowired
    private JogadorRepository jogadorRepository;
    @Autowired
    private PremiacaoService premiacaoService;
    @Autowired
    private BilheteriaService bilheteriaService;
    @Autowired
    private SalarioService salarioService;

    @Test
    void premiacaoCreditaCampeaoEViceQuandoConfigurados() {
        ClubeEntity campeao = clubeComSaldo("Campeao", BigDecimal.ZERO);
        ClubeEntity vice = clubeComSaldo("Vice", BigDecimal.ZERO);

        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome("Liga");
        campeonato.setPais("Brasil");
        campeonato.setPremiacaoCampeao(new BigDecimal("1000000"));
        campeonato.setPremiacaoVice(new BigDecimal("400000"));

        premiacaoService.premiar(campeonato, campeao, vice);

        assertThat(recarregar(campeao).getSaldo()).isEqualByComparingTo("1000000");
        assertThat(recarregar(vice).getSaldo()).isEqualByComparingTo("400000");
    }

    @Test
    void premiacaoNaoPagaViceQuandoNaoConfigurado() {
        ClubeEntity campeao = clubeComSaldo("Campeao2", BigDecimal.ZERO);
        ClubeEntity vice = clubeComSaldo("Vice2", BigDecimal.ZERO);

        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome("Copa");
        campeonato.setPais("Brasil");
        campeonato.setPremiacaoCampeao(new BigDecimal("500000"));

        premiacaoService.premiar(campeonato, campeao, vice);

        assertThat(recarregar(campeao).getSaldo()).isEqualByComparingTo("500000");
        assertThat(recarregar(vice).getSaldo()).isEqualByComparingTo("0");
    }

    @Test
    void bilheteriaCreditaMandanteEMaisPublicoParaTimesFortes() {
        ClubeEntity mandanteForte = clubeComSaldo("Mandante Forte", BigDecimal.ZERO);
        mandanteForte.setPrecoIngresso(new BigDecimal("100"));
        clubeRepository.save(mandanteForte);
        ClubeEntity visitanteForte = clubeComSaldo("Visitante Forte", BigDecimal.ZERO);

        criarJogadores(mandanteForte, 90, 11);
        criarJogadores(visitanteForte, 90, 11);

        bilheteriaService.registrarBilheteria(mandanteForte, visitanteForte);
        BigDecimal receitaForte = recarregar(mandanteForte).getSaldo();
        assertThat(receitaForte).isGreaterThan(BigDecimal.ZERO);

        ClubeEntity mandanteFraco = clubeComSaldo("Mandante Fraco", BigDecimal.ZERO);
        mandanteFraco.setPrecoIngresso(new BigDecimal("100"));
        clubeRepository.save(mandanteFraco);
        ClubeEntity visitanteFraco = clubeComSaldo("Visitante Fraco", BigDecimal.ZERO);

        criarJogadores(mandanteFraco, 30, 11);
        criarJogadores(visitanteFraco, 30, 11);

        bilheteriaService.registrarBilheteria(mandanteFraco, visitanteFraco);
        BigDecimal receitaFraco = recarregar(mandanteFraco).getSaldo();

        assertThat(receitaForte).isGreaterThan(receitaFraco);
    }

    @Test
    void salarioDebitaEDemiteTecnicoQuandoDividaUltrapassaLimite() {
        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setNome("Tecnico X");
        tecnico.setEmail("tec@x.com");
        tecnico.setSenha("123");
        tecnico = tecnicoRepository.save(tecnico);

        ClubeEntity clube = clubeComSaldo("Clube Endividado", new BigDecimal("-200"));
        clube.setTecnico(tecnico);
        clube = clubeRepository.save(clube);

        criarJogadoresComValor(clube, 50, 3, new BigDecimal("100"));

        salarioService.cobrarSalarios(clube);

        ClubeEntity atualizado = recarregar(clube);
        assertThat(atualizado.getSaldo()).isLessThan(BigDecimal.ZERO);
        assertThat(atualizado.getTecnico()).isNull();
    }

    private ClubeEntity clubeComSaldo(String nome, BigDecimal saldo) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setSaldo(saldo);
        return clubeRepository.save(clube);
    }

    private ClubeEntity recarregar(ClubeEntity clube) {
        return clubeRepository.findById(clube.getId()).orElseThrow();
    }

    private void criarJogadores(ClubeEntity clube, int forca, int quantidade) {
        for (int i = 0; i < quantidade; i++) {
            Jogador j = new Jogador("J" + i + "-" + clube.getId(), "MEIO_CAMPO", forca, false, false, clube);
            j.setValorMercado(new BigDecimal("1000"));
            jogadorRepository.save(j);
        }
    }

    private void criarJogadoresComValor(ClubeEntity clube, int forca, int quantidade, BigDecimal valor) {
        for (int i = 0; i < quantidade; i++) {
            Jogador j = new Jogador("JV" + i + "-" + clube.getId(), "MEIO_CAMPO", forca, false, false, clube);
            j.setValorMercado(valor);
            jogadorRepository.save(j);
        }
    }
}
