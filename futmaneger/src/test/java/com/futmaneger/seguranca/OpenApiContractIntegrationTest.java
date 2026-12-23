package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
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
                .getContentAsString(StandardCharsets.UTF_8);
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
        assertThat(openApi.at("/paths/~1escalacao~1disponibilidade/get/responses/200/content/application~1json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/EscalacaoDisponibilidadeResponseDTO");
        assertThat(openApi.at("/paths/~1escalacao~1disponibilidade/get/responses/400/$ref").asText())
                .isEqualTo("#/components/responses/BadRequest");
        assertThat(openApi.at("/paths/~1escalacao~1disponibilidade/get/responses/401/$ref").asText())
                .isEqualTo("#/components/responses/Unauthorized");
        assertThat(openApi.at("/paths/~1escalacao/post/responses/200/content/application~1json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/EscalacaoResponseDTO");
        assertThat(openApi.at("/paths/~1escalacao/post/responses/400/$ref").asText())
                .isEqualTo("#/components/responses/BadRequest");
        assertThat(openApi.at("/paths/~1escalacao/post/responses/404/$ref").asText())
                .isEqualTo("#/components/responses/NotFound");
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/minItems")
                .asInt()).isEqualTo(11);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/maxItems")
                .asInt()).isEqualTo(11);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/uniqueItems")
                .asBoolean()).isTrue();
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/reservas/minItems")
                .asInt()).isEqualTo(6);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/formacao/enum").toString())
                .contains("4-4-2", "4-3-3", "3-5-2");
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/required").toString())
                .contains("titulares", "reservas", "formacao");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/situacao/enum")
                .toString()).contains("ESCALAVEL", "BUSCAR_REFORCOS");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/formacaoRecomendada/enum")
                .toString()).contains("4-4-2", "4-3-3", "3-5-2");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/formacoes/minItems")
                .asInt()).isEqualTo(3);
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/required").toString())
                .contains("situacao", "totalJogadores", "elenco", "formacaoRecomendada", "formacoes");
        assertThat(openApi.at("/components/schemas/JogadorRequestDTO/properties/posicao/enum").toString())
                .contains("GOLEIRO", "LATERAL", "MEIO_CAMPO");
        assertThat(openApi.at("/components/responses/Conflict/content/application~1problem+json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(openApi.at("/components/responses/NotFound/content/application~1problem+json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(openApi.at("/components/schemas/ProblemDetail/properties/status/type").asText())
                .isEqualTo("integer");
    }

    @Test
    void snapshotEstaticoDocumentaAsRotasDaDiretoria() throws Exception {
        ClassPathResource resource = new ClassPathResource("doc/openapi.json");
        JsonNode openApi = objectMapper.readTree(resource.getInputStream());

        assertThat(openApi.at("/paths/~1diretoria~1metas/get/responses/200/content/*~1*/schema/$ref").asText())
                .isEqualTo("#/components/schemas/MetasDiretoriaResponseDTO");
        assertThat(openApi.at("/paths/~1diretoria~1confianca/get/responses/200/content/*~1*/schema/$ref").asText())
                .isEqualTo("#/components/schemas/ConfiancaResponseDTO");
        assertThat(openApi.at("/paths/~1diretoria~1mensagens/get/parameters/0/name").asText())
                .isEqualTo("apenasNaoLidas");
        assertThat(openApi.at("/paths/~1diretoria~1mensagens~1{id}~1lida/patch/responses/404/$ref").asText())
                .isEqualTo("#/components/responses/NotFound");
        assertThat(openApi.at("/paths/~1diretoria~1clubes-disponiveis/get/responses/403/$ref").asText())
                .isEqualTo("#/components/responses/Forbidden");
        assertThat(openApi.at("/paths/~1diretoria~1clube/post/requestBody/content/application~1json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/EscolherClubeRequestDTO");
        assertThat(openApi.at("/components/schemas/EscolherClubeRequestDTO/required").toString())
                .contains("clubeId");
        assertThat(openApi.at("/components/schemas/MensagemDiretoriaResponseDTO/properties/tipo/enum").toString())
                .contains("METAS_TEMPORADA", "AVISO", "ULTIMATO", "DEMISSAO", "META_CUMPRIDA", "META_FALHOU");
        assertThat(openApi.at("/components/schemas/AvancoTemporadaResponseDTO/properties/situacao/enum").toString())
                .contains("AGUARDANDO_USUARIO", "SEM_PENDENCIAS", "LIMITE_ATINGIDO", "ERRO", "DEMITIDO");
    }
    @Test
    void snapshotEstaticoDocumentaDisponibilidadeEPosicoesCanonicas() throws Exception {
        ClassPathResource resource = new ClassPathResource("doc/openapi.json");
        JsonNode openApi = objectMapper.readTree(resource.getInputStream());

        assertThat(openApi.at(
                "/paths/~1escalacao~1disponibilidade/get/responses/200/content/application~1json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/EscalacaoDisponibilidadeResponseDTO");
        assertThat(openApi.at("/paths/~1escalacao~1disponibilidade/get/responses/400/$ref").asText())
                .isEqualTo("#/components/responses/BadRequest");
        assertThat(openApi.at("/paths/~1escalacao/post/responses/404/$ref").asText())
                .isEqualTo("#/components/responses/NotFound");
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/minItems")
                .asInt()).isEqualTo(11);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/maxItems")
                .asInt()).isEqualTo(11);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/titulares/uniqueItems")
                .asBoolean()).isTrue();
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/reservas/minItems")
                .asInt()).isEqualTo(6);
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/properties/formacao/enum").toString())
                .contains("4-4-2", "4-3-3", "3-5-2");
        assertThat(openApi.at("/components/schemas/EscalacaoRequestDTO/required").toString())
                .contains("titulares", "reservas", "formacao");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/situacao/enum")
                .toString()).contains("ESCALAVEL", "BUSCAR_REFORCOS");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/formacaoRecomendada/enum")
                .toString()).contains("4-4-2", "4-3-3", "3-5-2");
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/properties/formacoes/minItems")
                .asInt()).isEqualTo(3);
        assertThat(openApi.at("/components/schemas/EscalacaoDisponibilidadeResponseDTO/required").toString())
                .contains("situacao", "totalJogadores", "elenco", "formacaoRecomendada", "formacoes");
        assertThat(openApi.at(
                "/components/schemas/ElencoPorSetor/properties/posicoesDesconhecidas/type")
                .asText()).isEqualTo("integer");
        assertThat(openApi.at("/components/schemas/JogadorRequestDTO/properties/posicao/enum").toString())
                .contains("GOLEIRO", "ZAGUEIRO", "LATERAL", "MEIO_CAMPO", "ATACANTE");
        assertThat(openApi.at("/components/responses/NotFound/content/application~1problem+json/schema/$ref")
                .asText()).isEqualTo("#/components/schemas/ProblemDetail");

        String response = mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode dinamico = objectMapper.readTree(response);
        for (String ponteiro : new String[] {
                "/paths/~1escalacao",
                "/paths/~1escalacao~1disponibilidade",
                "/paths/~1escalacao~1teste",
                "/components/schemas/EscalacaoRequestDTO",
                "/components/schemas/EscalacaoDisponibilidadeResponseDTO",
                "/components/schemas/ElencoPorSetor",
                "/components/schemas/FormacaoDisponibilidade",
                "/components/responses/NotFound"
        }) {
            assertThat(openApi.at(ponteiro))
                    .as("Snapshot estático deve coincidir com o OpenAPI dinâmico em %s", ponteiro)
                    .isEqualTo(dinamico.at(ponteiro));
        }
    }
}
