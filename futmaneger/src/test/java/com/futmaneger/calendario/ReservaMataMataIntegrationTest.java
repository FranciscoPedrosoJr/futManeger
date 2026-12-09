package com.futmaneger.calendario;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.dto.CriarTemporadaRequestDTO;
import com.futmaneger.application.dto.GerarRodadasRequestDTO;
import com.futmaneger.application.dto.SituacaoAvanco;
import com.futmaneger.application.usecase.calendario.AvancarTemporadaUseCase;
import com.futmaneger.application.usecase.rodadas.GerarRodadasUseCase;
import com.futmaneger.application.usecase.temporada.AdicionarCampeonatoNaTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.CriarTemporadaUseCase;
import com.futmaneger.application.usecase.temporada.IniciarTemporadaUseCase;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.repository.JogadorRepository;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.EdicaoCampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ReservaCalendarioMataMataRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_reserva_mata_mata;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ReservaMataMataIntegrationTest {

    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private JogadorRepository jogadorRepository;
    @Autowired private CampeonatoRepository campeonatoRepository;
    @Autowired private EdicaoCampeonatoRepository edicaoRepository;
    @Autowired private ReservaCalendarioMataMataRepository reservaRepository;
    @Autowired private CriarTemporadaUseCase criarTemporada;
    @Autowired private AdicionarCampeonatoNaTemporadaUseCase adicionarCampeonato;
    @Autowired private GerarRodadasUseCase gerarRodadas;
    @Autowired private IniciarTemporadaUseCase iniciarTemporada;
    @Autowired private AvancarTemporadaUseCase avancarTemporada;

    @AfterEach
    void limparAutenticacao() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reservaFinalAntesDeAgendarLigaEAvancoNaoTrava() {
        List<ClubeEntity> clubes = criarClubes(6);
        CampeonatoEntity estadual = campeonato("Estadual com reserva",
                CampeonatoEntity.TipoCampeonato.MATA_MATA, 4, 1, 1);
        CampeonatoEntity liga = campeonato("Liga concorrente",
                CampeonatoEntity.TipoCampeonato.PONTOS_CORRIDOS, 6, 1, 2);
        Long temporadaId = criarTemporada.executar(new CriarTemporadaRequestDTO(2091)).id();

        Long edicaoEstadual = adicionarCampeonato.executar(temporadaId, estadual.getId(),
                ids(clubes.subList(0, 4))).campeonatos().get(0).edicaoId();
        var temporada = adicionarCampeonato.executar(temporadaId, liga.getId(), ids(clubes));
        Long edicaoLiga = temporada.campeonatos().stream()
                .filter(c -> c.campeonatoId().equals(liga.getId())).findFirst().orElseThrow().edicaoId();
        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoEstadual));
        gerarRodadas.executar(new GerarRodadasRequestDTO(edicaoLiga));

        iniciarTemporada.executar(temporadaId);

        var edicao = edicaoRepository.findById(edicaoEstadual).orElseThrow();
        assertThat(reservaRepository.findByEdicaoOrderByOrdemAsc(edicao)).hasSize(1);

        TecnicoEntity tecnico = new TecnicoEntity();
        tecnico.setNome("Tecnico fora");
        tecnico.setEmail("tecnico.reserva@teste.com");
        tecnico.setSenha("123456");
        tecnico = tecnicoRepository.save(tecnico);
        ClubeEntity clubeFora = clubeRepository.save(new ClubeEntity("Clube fora", "SP", "Brasil"));
        clubeFora.setTecnico(tecnico);
        clubeRepository.save(clubeFora);
        var usuario = new User(tecnico.getEmail(), "", Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities()));

        var avanco = avancarTemporada.executar(temporadaId);

        assertThat(avanco.situacao()).isEqualTo(SituacaoAvanco.SEM_PENDENCIAS);
        assertThat(reservaRepository.findByEdicaoOrderByOrdemAsc(edicao)).isEmpty();
    }

    private CampeonatoEntity campeonato(String nome, CampeonatoEntity.TipoCampeonato tipo,
                                         int quantidade, int mesInicio, int mesFim) {
        CampeonatoEntity campeonato = new CampeonatoEntity();
        campeonato.setNome(nome);
        campeonato.setPais("Brasil");
        campeonato.setAbrangencia(AbrangenciaCampeonato.NACIONAL);
        campeonato.setTipo(tipo);
        campeonato.setQuantidadeClubes(quantidade);
        campeonato.setMesInicio(mesInicio);
        campeonato.setMesFim(mesFim);
        return campeonatoRepository.save(campeonato);
    }

    private List<ClubeEntity> criarClubes(int quantidade) {
        List<ClubeEntity> clubes = new ArrayList<>();
        for (int i = 1; i <= quantidade; i++) {
            ClubeEntity clube = clubeRepository.save(new ClubeEntity("Reserva " + i, "SP", "Brasil"));
            criarElenco(clube);
            clubes.add(clube);
        }
        return clubes;
    }

    private void criarElenco(ClubeEntity clube) {
        String[] posicoes = {
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE",
                "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE"
        };
        for (int i = 0; i < posicoes.length; i++) {
            Jogador jogador = new Jogador(posicoes[i] + clube.getId(), posicoes[i],
                    60 + i, false, false, clube);
            jogador.setValorMercado(new BigDecimal("1000000"));
            jogadorRepository.save(jogador);
        }
    }

    private List<Long> ids(List<ClubeEntity> clubes) {
        return clubes.stream().map(ClubeEntity::getId).toList();
    }
}
