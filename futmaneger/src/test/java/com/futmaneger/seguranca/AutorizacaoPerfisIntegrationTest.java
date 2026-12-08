package com.futmaneger.seguranca;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    private String tokenAdmin;
    private String tokenTecnico;

    @BeforeEach
    void configurarUsuarios() {
        TecnicoEntity admin = salvarTecnico("Administrador", "admin.perfis@teste.com", PerfilAcesso.ADMIN);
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

    @Test
    void tecnicoNaoAcessaOperacoesAdministrativas() throws Exception {
        mockMvc.perform(get("/buscar/tecnicos")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/cadastrar/clubes")
                        .header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(novoClubeJson()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/financeiro/clubes/1/extrato")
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
                tecnico.getPerfil()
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
