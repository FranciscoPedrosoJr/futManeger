package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futmaneger.domain.entity.Jogador;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.JogadorJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.JwtService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_propriedade_clube;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class PropriedadeClubeIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TecnicoJpaRepository tecnicoRepository;

    @Autowired
    private ClubeJpaRepository clubeRepository;

    @Autowired
    private JogadorJpaRepository jogadorRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private ClubeEntity clubeAutenticado;
    private ClubeEntity clubeAdversario;
    private Jogador jogadorDoUsuario;
    private Jogador jogadorDoMercado;
    private Jogador jogadorAdversario;
    private String tokenTecnico;

    @BeforeEach
    void configurarCenario() {
        TecnicoEntity tecnico = salvarTecnico("Técnico A", "tecnico.a@teste.com");
        TecnicoEntity outroTecnico = salvarTecnico("Técnico B", "tecnico.b@teste.com");
        clubeAutenticado = salvarClube("Clube A", tecnico);
        clubeAdversario = salvarClube("Clube B", outroTecnico);
        jogadorDoUsuario = salvarJogador("Jogador A", clubeAutenticado);
        jogadorDoMercado = salvarJogador("Jogador negociável", clubeAdversario);
        jogadorAdversario = salvarJogador("Jogador B", clubeAdversario);
        tokenTecnico = gerarToken(tecnico);
    }

    @Test
    void consultasDoMeuClubeIgnoramIdsDeOutrosClubes() throws Exception {
        mockMvc.perform(get("/vinculo/meu-clube")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clubeId").value(clubeAutenticado.getId()));

        mockMvc.perform(get("/financeiro/meu-clube/extrato")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clubeId").value(clubeAutenticado.getId()));

        mockMvc.perform(get("/financeiro/clubes/{clubeId}/extrato", clubeAdversario.getId())
                        .header("Authorization", bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void escalacaoUsaClubeDoTokenERecusaJogadorAdversario() throws Exception {
        List<Long> titularesPropios = salvarJogadores(clubeAutenticado,
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE", "ATACANTE");
        List<Long> reservasPropias = salvarJogadores(clubeAutenticado,
                "GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE");
        String escalacaoPropria = objectMapper.writeValueAsString(Map.of(
                "clubeId", clubeAdversario.getId(),
                "titulares", titularesPropios,
                "reservas", reservasPropias,
                "formacao", "4-3-3"
        ));
        mockMvc.perform(post("/escalacao")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(escalacaoPropria))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeClube").value(clubeAutenticado.getNome()));

        List<Long> titularesAdversarios = salvarJogadores(clubeAdversario,
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE", "ATACANTE", "ATACANTE");
        String escalacaoAdversaria = objectMapper.writeValueAsString(Map.of(
                "titulares", titularesAdversarios,
                "reservas", reservasPropias,
                "formacao", "4-3-3"
        ));
        mockMvc.perform(post("/escalacao")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(escalacaoAdversaria))
                .andExpect(status().isForbidden());
    }

    @Test
    void disponibilidadeUsaElencoDoTokenEExigeAutenticacao() throws Exception {
        salvarJogadores(clubeAutenticado,
                "GOLEIRO", "ZAGUEIRO", "ZAGUEIRO", "ZAGUEIRO", "LATERAL",
                "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "MEIO_CAMPO", "ATACANTE",
                "ATACANTE", "ATACANTE", "ATACANTE", "ATACANTE", "ATACANTE", "ATACANTE");

        mockMvc.perform(get("/escalacao/disponibilidade")
                        .header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ESCALAVEL"))
                .andExpect(jsonPath("$.totalJogadores").value(17))
                .andExpect(jsonPath("$.elenco.goleiros").value(1))
                .andExpect(jsonPath("$.elenco.defensores").value(4))
                .andExpect(jsonPath("$.elenco.meioCampistas").value(4))
                .andExpect(jsonPath("$.elenco.posicoesDesconhecidas").value(0))
                .andExpect(jsonPath("$.formacaoRecomendada").value("4-4-2"));

        mockMvc.perform(get("/escalacao/disponibilidade"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void filtroDePosicaoIgnoraCaixaEEspacosDeDadosLegados() {
        Jogador legado = new Jogador("Legado", " ataCante ", 70, false, false, clubeAutenticado);
        legado.setValorMercado(new BigDecimal("1000"));
        jogadorRepository.save(legado);

        List<Jogador> encontrados = jogadorRepository.findAll(
                com.futmaneger.infrastructure.specification.JogadorSpecification.comFiltros(
                        new com.futmaneger.application.dto.JogadorFiltroDTO(
                                "Legado", null, " ATACANTE ")));

        assertThat(encontrados).extracting(Jogador::getNome).containsExactly("Legado");
    }

    @Test
    void disponibilidadeRetornaBadRequestQuandoTecnicoNaoTemClube() throws Exception {
        TecnicoEntity tecnicoSemClube = salvarTecnico(
                "Técnico sem clube", "tecnico.sem.clube@teste.com");
        String tokenSemClube = gerarToken(tecnicoSemClube);

        mockMvc.perform(get("/escalacao/disponibilidade")
                        .header("Authorization", "Bearer " + tokenSemClube))
                .andExpect(status().isBadRequest());
    }

    @Test
    void escalacaoRetornaProblemDetailParaValidacaoEJogadoresInexistentes() throws Exception {
        String quantidadeInvalida = objectMapper.writeValueAsString(Map.of(
                "titulares", List.of(jogadorDoUsuario.getId()),
                "reservas", List.of(),
                "formacao", "4-4-2"
        ));
        mockMvc.perform(post("/escalacao")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quantidadeInvalida))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("exatamente 11 titulares")));

        List<Long> idsInexistentes = java.util.stream.LongStream
                .rangeClosed(10_000, 10_016).boxed().toList();
        String jogadoresInexistentes = objectMapper.writeValueAsString(Map.of(
                "titulares", idsInexistentes.subList(0, 11),
                "reservas", idsInexistentes.subList(11, 17),
                "formacao", "4-4-2"
        ));
        mockMvc.perform(post("/escalacao")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jogadoresInexistentes))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("não foram encontrados")));
    }

    @Test
    void transferenciasUsamClubeDoTokenEProtegemElencoAdversario() throws Exception {
        String compra = objectMapper.writeValueAsString(Map.of(
                "clubeId", clubeAdversario.getId(),
                "jogadorId", jogadorDoMercado.getId()
        ));
        mockMvc.perform(post("/transferencias/comprar")
                        .header("Authorization", bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(compra))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clubeId").value(clubeAutenticado.getId()));

        Jogador jogadorComprado = jogadorRepository.findById(jogadorDoMercado.getId()).orElseThrow();
        assertThat(jogadorComprado.getClube().getId()).isEqualTo(clubeAutenticado.getId());

        mockMvc.perform(post("/transferencias/jogadores/{id}/vender", jogadorAdversario.getId())
                        .header("Authorization", bearer()))
                .andExpect(status().isForbidden());
        assertThat(jogadorAdversario.getClube().getId()).isEqualTo(clubeAdversario.getId());
    }

    private TecnicoEntity salvarTecnico(String nome, String email) {
        TecnicoEntity tecnico = new TecnicoEntity(
                null,
                nome,
                email,
                passwordEncoder.encode("senha"),
                PerfilAcesso.TECNICO
        );
        return tecnicoRepository.save(tecnico);
    }

    private ClubeEntity salvarClube(String nome, TecnicoEntity tecnico) {
        ClubeEntity clube = new ClubeEntity(nome, "SP", "Brasil");
        clube.setTecnico(tecnico);
        return clubeRepository.save(clube);
    }

    private List<Long> salvarJogadores(ClubeEntity clube, String... posicoes) {
        List<Long> ids = new java.util.ArrayList<>();
        for (String posicao : posicoes) {
            Jogador jogador = new Jogador(posicao + "-" + ids.size() + "-" + clube.getId(), posicao, 70, false, false, clube);
            jogador.setValorMercado(new BigDecimal("1000"));
            ids.add(jogadorRepository.save(jogador).getId());
        }
        return ids;
    }

    private Jogador salvarJogador(String nome, ClubeEntity clube) {
        Jogador jogador = new Jogador(nome, "ATACANTE", 70, false, false, clube);
        jogador.setValorMercado(new BigDecimal("1000"));
        return jogadorRepository.save(jogador);
    }

    private String gerarToken(TecnicoEntity tecnico) {
        Tecnico usuario = new Tecnico(
                tecnico.getId(),
                tecnico.getNome(),
                tecnico.getEmail(),
                tecnico.getSenha(),
                tecnico.getPerfil(),
                tecnico.getVersaoToken()
        );
        return jwtService.gerarTokenTecnico(usuario);
    }

    private String bearer() {
        return "Bearer " + tokenTecnico;
    }
}
