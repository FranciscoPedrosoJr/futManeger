package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_credenciais;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CredenciaisTecnicoIntegrationTest {
    private static final String SENHA_ORIGINAL = "senha-segura-123";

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

    @Test
    void cadastroCodificaSenhaELoginComparaComHash() throws Exception {
        String cadastro = objectMapper.writeValueAsString(Map.of(
                "nome", "Técnico Seguro",
                "email", "Seguro@Teste.COM",
                "senha", SENHA_ORIGINAL,
                "perfil", "ADMIN"
        ));

        mockMvc.perform(post("/api/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cadastro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.senha").doesNotExist());

        TecnicoEntity tecnico = tecnicoRepository.findByEmail("seguro@teste.com").orElseThrow();
        assertThat(tecnico.getSenha()).isNotEqualTo(SENHA_ORIGINAL);
        assertThat(passwordEncoder.matches(SENHA_ORIGINAL, tecnico.getSenha())).isTrue();
        assertThat(tecnico.getPerfil()).isEqualTo(PerfilAcesso.TECNICO);

        String login = objectMapper.writeValueAsString(Map.of(
                "email", "SEGURO@TESTE.COM",
                "senha", SENHA_ORIGINAL
        ));
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.perfil").value("TECNICO"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token")
                .asText();
        mockMvc.perform(get("/paises")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void cadastroRecusaVariacaoDeEmailJaCadastrado() throws Exception {
        String primeiroCadastro = objectMapper.writeValueAsString(Map.of(
                "nome", "Primeiro Técnico",
                "email", "Collision@Example.COM",
                "senha", SENHA_ORIGINAL
        ));
        mockMvc.perform(post("/api/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(primeiroCadastro))
                .andExpect(status().isOk());

        String cadastroDuplicado = objectMapper.writeValueAsString(Map.of(
                "nome", "Segundo Técnico",
                "email", " collision@example.com ",
                "senha", SENHA_ORIGINAL
        ));
        mockMvc.perform(post("/api/auth/registrar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cadastroDuplicado))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de cadastro"))
                .andExpect(jsonPath("$.detail").value("Já existe uma conta com este e-mail"));
    }

    @Test
    @WithMockUser(username = "admin@teste.com", roles = "ADMIN")
    void atualizacaoRecusaEmailDeOutraConta() throws Exception {
        TecnicoEntity primeiro = tecnicoRepository.saveAndFlush(
                novoTecnico("Primeiro", "primeiro@teste.com", SENHA_ORIGINAL)
        );
        TecnicoEntity segundo = tecnicoRepository.saveAndFlush(
                novoTecnico("Segundo", "segundo@teste.com", SENHA_ORIGINAL)
        );
        String atualizacao = objectMapper.writeValueAsString(Map.of(
                "email", " PRIMEIRO@TESTE.COM "
        ));

        mockMvc.perform(put("/editar/tecnico/{id}", segundo.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizacao))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe uma conta com este e-mail"));

        assertThat(tecnicoRepository.findById(primeiro.getId()).orElseThrow().getEmail())
                .isEqualTo("primeiro@teste.com");
        assertThat(tecnicoRepository.findById(segundo.getId()).orElseThrow().getEmail())
                .isEqualTo("segundo@teste.com");
    }

    @Test
    void loginRecusaSenhaIncorreta() throws Exception {
        TecnicoEntity tecnico = novoTecnico("Login", "login@teste.com", SENHA_ORIGINAL);
        tecnicoRepository.save(tecnico);
        String login = objectMapper.writeValueAsString(Map.of(
                "email", tecnico.getEmail(),
                "senha", "senha-incorreta"
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "admin@teste.com", roles = "ADMIN")
    void atualizacaoCodificaNovaSenhaENaoRetornaHash() throws Exception {
        TecnicoEntity tecnico = tecnicoRepository.save(
                novoTecnico("Técnico Atualizado", "atualizado@teste.com", SENHA_ORIGINAL)
        );
        String novaSenha = "nova-senha-456";
        String atualizacao = objectMapper.writeValueAsString(Map.of("senha", novaSenha));

        mockMvc.perform(put("/editar/tecnico/{id}", tecnico.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizacao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senha").doesNotExist());

        TecnicoEntity atualizado = tecnicoRepository.findById(tecnico.getId()).orElseThrow();
        assertThat(atualizado.getSenha()).isNotEqualTo(novaSenha);
        assertThat(passwordEncoder.matches(novaSenha, atualizado.getSenha())).isTrue();
    }

    @Test
    @WithMockUser(username = "admin@teste.com", roles = "ADMIN")
    void consultasDeTecnicosEClubesNaoRetornamSenha() throws Exception {
        TecnicoEntity tecnico = tecnicoRepository.save(
                novoTecnico("Técnico Consultado", "consultado@teste.com", SENHA_ORIGINAL)
        );
        ClubeEntity clube = new ClubeEntity("Clube Seguro", "SP", "Brasil");
        clube.setTecnico(tecnico);
        clubeRepository.save(clube);

        mockMvc.perform(get("/buscar/tecnicos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email", hasItem(tecnico.getEmail())))
                .andExpect(jsonPath("$[*].senha").doesNotExist());

        mockMvc.perform(get("/buscar/clubes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tecnico.email").value(tecnico.getEmail()))
                .andExpect(jsonPath("$[0].tecnico.senha").doesNotExist());

        String tecnicoSerializado = objectMapper.writeValueAsString(tecnico);
        assertThat(tecnicoSerializado).doesNotContain("senha", tecnico.getSenha());
    }

    private TecnicoEntity novoTecnico(String nome, String email, String senha) {
        return new TecnicoEntity(null, nome, email, passwordEncoder.encode(senha));
    }
}
