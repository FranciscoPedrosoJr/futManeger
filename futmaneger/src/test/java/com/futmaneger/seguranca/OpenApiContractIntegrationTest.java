package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_openapi;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "springdoc.api-docs.path=/api-docs"
})
class OpenApiContractIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void documentaServidorJwtEPrincipaisErros() throws Exception {
        String response = mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode openApi = objectMapper.readTree(response);

        assertThat(openApi.at("/servers/0/url").asText()).isEqualTo("/");
        assertThat(openApi.at("/components/securitySchemes/bearerAuth/scheme").asText())
                .isEqualTo("bearer");
        assertThat(openApi.at("/paths/~1api~1auth~1registrar/post/responses/409/$ref").asText())
                .isEqualTo("#/components/responses/Conflict");
        assertThat(openApi.at("/paths/~1editar~1tecnico~1{id}/put/responses/401/$ref").asText())
                .isEqualTo("#/components/responses/Unauthorized");
        assertThat(openApi.at("/paths/~1editar~1tecnico~1{id}/put/responses/403/$ref").asText())
                .isEqualTo("#/components/responses/Forbidden");
        assertThat(openApi.at("/paths/~1editar~1tecnico~1{id}/put/responses/409/$ref").asText())
                .isEqualTo("#/components/responses/Conflict");
        assertThat(openApi.at("/paths/~1buscar~1clubes/get/responses/401/$ref").asText())
                .isEqualTo("#/components/responses/Unauthorized");
        assertThat(openApi.at("/components/responses/Conflict/content/application~1problem+json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(openApi.at("/components/schemas/ProblemDetail/properties/status/type").asText())
                .isEqualTo("integer");
    }
}
