package com.futmaneger.seguranca;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.JwtService;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_autorizacao_perfis;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class AutorizacaoPerfisIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TecnicoJpaRepository tecnicoRepository;

    @Autowired
    private ClubeJpaRepository clubeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private TecnicoEntity admin;
    private String tokenAdmin;
    private String tokenTecnico;

    @BeforeEach
    void configurarUsuarios() {
        admin = salvarTecnico("Administrador", "admin.perfis@teste.com", PerfilAcesso.ADMIN);
        TecnicoEntity tecnico = salvarTecnico("Técnico", "tecnico.perfis@teste.com", PerfilAcesso.TECNICO);
        tokenAdmin = gerarToken(admin);
        tokenTecnico = gerarToken(tecnico);
        clubeRepository.save(new ClubeEntity("Clube Existente", "SP", "Brasil"));
    }

    @Test
    void exigeAutenticacaoEmRotasProtegidas() throws Exception {
        mockMvc.perform(get("/buscar/clubes"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/buscar/clubes")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "TECNICO recebe 403 em {0} {1}")
    @MethodSource("rotasAdministrativas")
    void tecnicoNaoAcessaOperacoesAdministrativas(HttpMethod method, String path) throws Exception {
        mockMvc.perform(request(method, path)
                        .header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "ADMIN recebe 403 e TECNICO e autorizado em {0} {1}")
    @MethodSource("rotasDaDiretoria")
    void rotasDaDiretoriaSaoExclusivasDoTecnico(HttpMethod method, String path) throws Exception {
        mockMvc.perform(request(method, path)
                        .header("Authorization", bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubeId\":1}"))
                .andExpect(status().isForbidden());
        int statusTecnico = mockMvc.perform(request(method, path)
                        .header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubeId\":1}"))
                .andReturn().getResponse().getStatus();
        org.assertj.core.api.Assertions.assertThat(statusTecnico).isNotIn(401, 403);
    }

    static Stream<Arguments> rotasDaDiretoria() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/diretoria/metas"),
                Arguments.of(HttpMethod.GET, "/diretoria/confianca"),
                Arguments.of(HttpMethod.GET, "/diretoria/mensagens"),
                Arguments.of(HttpMethod.PATCH, "/diretoria/mensagens/1/lida"),
                Arguments.of(HttpMethod.GET, "/diretoria/clubes-disponiveis"),
                Arguments.of(HttpMethod.POST, "/diretoria/clube")
        );
    }
    @Test
    void rotasNaoMapeadasFalhamFechadas() throws Exception {
        mockMvc.perform(post("/operacao-futura-nao-mapeada")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/buscar/operacao-futura")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/temporadas/1/consulta-futura")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/transferencias/operacao-futura")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorAcessaOperacoesAdministrativas() throws Exception {
        mockMvc.perform(get("/buscar/tecnicos")
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].perfil").value("ADMIN"));

        mockMvc.perform(post("/cadastrar/clubes")
                        .header("Authorization", bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(novoClubeJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Clube Administrativo"));
    }

    @Test
    void tecnicoContinuaAcessandoConsultasComuns() throws Exception {
        mockMvc.perform(get("/buscar/clubes")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Clube Existente"));

        mockMvc.perform(get("/paises")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk());
    }

    @Test
    void tokenDeContaExcluidaDeixaDeAutenticar() throws Exception {
        tecnicoRepository.delete(admin);
        tecnicoRepository.flush();

        mockMvc.perform(get("/buscar/tecnicos")
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void trocaDeSenhaInvalidaTokensAnteriores() throws Exception {
        String atualizacao = objectMapper.writeValueAsString(Map.of("senha", "nova-senha-segura-123"));
        mockMvc.perform(put("/editar/tecnico/{id}", admin.getId())
                        .header("Authorization", bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizacao))
                .andExpect(status().isOk());

        mockMvc.perform(get("/buscar/tecnicos")
                        .header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isUnauthorized());

        String login = objectMapper.writeValueAsString(Map.of(
                "email", admin.getEmail(),
                "senha", "nova-senha-segura-123"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("ADMIN"));
    }

    private static Stream<Arguments> rotasAdministrativas() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/h2-console/"),
                Arguments.of(HttpMethod.GET, "/buscar/tecnicos"),
                Arguments.of(HttpMethod.GET, "/financeiro/clubes/1/extrato"),
                Arguments.of(HttpMethod.GET, "/financeiro/clubes/1/painel"),
                Arguments.of(HttpMethod.POST, "/cadastrar/clubes"),
                Arguments.of(HttpMethod.POST, "/cadastrar/jogadores"),
                Arguments.of(HttpMethod.POST, "/cadastrar/edicoes/1/rodadas"),
                Arguments.of(HttpMethod.POST, "/cadastrar/campeonatos"),
                Arguments.of(HttpMethod.POST, "/cadastrar/campeonatos-clubes"),
                Arguments.of(HttpMethod.PUT, "/editar/jogador/1"),
                Arguments.of(HttpMethod.PUT, "/editar/clube/1"),
                Arguments.of(HttpMethod.PUT, "/editar/tecnico/1"),
                Arguments.of(HttpMethod.PATCH, "/editar/clube-saldo"),
                Arguments.of(HttpMethod.PATCH, "/editar/campeonato/1/periodo"),
                Arguments.of(HttpMethod.DELETE, "/excluir/clubes/1"),
                Arguments.of(HttpMethod.DELETE, "/excluir/tecnicos/1"),
                Arguments.of(HttpMethod.DELETE, "/excluir/jogador/1"),
                Arguments.of(HttpMethod.POST, "/simulacoes"),
                Arguments.of(HttpMethod.POST, "/simulacoes/edicoes/1/rodadas/1/simulacoes"),
                Arguments.of(HttpMethod.POST, "/vinculo/tecnico-clube"),
                Arguments.of(HttpMethod.DELETE, "/vinculo/clube/1/tecnico/1/desvincular"),
                Arguments.of(HttpMethod.DELETE, "/vinculo/clube/1/jogador/1/desvincular"),
                Arguments.of(HttpMethod.GET, "/vinculo/tecnico/1/clube"),
                Arguments.of(HttpMethod.POST, "/paises"),
                Arguments.of(HttpMethod.POST, "/cotas-estaduais"),
                Arguments.of(HttpMethod.DELETE, "/cotas-estaduais/1"),
                Arguments.of(HttpMethod.POST, "/fases-campeonato"),
                Arguments.of(HttpMethod.DELETE, "/fases-campeonato/1"),
                Arguments.of(HttpMethod.POST, "/vinculos-classificacao"),
                Arguments.of(HttpMethod.DELETE, "/vinculos-classificacao/1"),
                Arguments.of(HttpMethod.POST, "/temporadas"),
                Arguments.of(HttpMethod.POST, "/temporadas/1/campeonatos/1"),
                Arguments.of(HttpMethod.POST, "/temporadas/1/campeonatos/1/clubes"),
                Arguments.of(HttpMethod.PATCH, "/temporadas/1/iniciar"),
                Arguments.of(HttpMethod.PATCH, "/temporadas/1/finalizar")
        );
    }

    private TecnicoEntity salvarTecnico(String nome, String email, PerfilAcesso perfil) {
        TecnicoEntity tecnico = new TecnicoEntity(
                null,
                nome,
                email,
                passwordEncoder.encode("senha"),
                perfil
        );
        return tecnicoRepository.save(tecnico);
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

    private String novoClubeJson() throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "nome", "Clube Administrativo",
                "pais", "Brasil",
                "estado", "SP",
                "ehSelecao", false
        ));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
