package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_admin_bootstrap;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "futmaneger.security.require-admin=true",
        "futmaneger.security.admin-email=Admin.Bootstrap@Teste.com",
        "futmaneger.security.admin-name=Administrador Bootstrap",
        "futmaneger.security.admin-password=senha-bootstrap-123"
})
class AdministradorBootstrapIntegrationTest {
    @Autowired
    private TecnicoJpaRepository tecnicoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void criaAdministradorAntesDoPrimeiroLogin() throws Exception {
        TecnicoEntity administrador = tecnicoRepository
                .findByEmail("admin.bootstrap@teste.com")
                .orElseThrow();
        assertThat(administrador.getPerfil()).isEqualTo(PerfilAcesso.ADMIN);
        assertThat(passwordEncoder.matches("senha-bootstrap-123", administrador.getSenha())).isTrue();

        String login = objectMapper.writeValueAsString(Map.of(
                "email", "Admin.Bootstrap@Teste.com",
                "senha", "senha-bootstrap-123"
        ));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("ADMIN"))
                .andExpect(jsonPath("$.token").isString());
    }
}
