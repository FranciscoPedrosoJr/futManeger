package com.futmaneger.diretoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.futmaneger.application.evento.PartidaFinalizadaEvent;
import com.futmaneger.application.evento.TecnicoVinculadoEvent;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.entity.MensagemDiretoriaEntity;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.entity.TipoMensagemDiretoria;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.MensagemDiretoriaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.JwtService;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_diretoria_api;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "futmaneger.diretoria.confianca-inicial=20",
        "futmaneger.diretoria.limite-aviso=15",
        "futmaneger.diretoria.limite-ultimato=8",
        "futmaneger.diretoria.carencia-jogos=0",
        "futmaneger.diretoria.diferenca-goleada=3",
        "futmaneger.diretoria.impacto-goleada=-10"
})
@Transactional
class DiretoriaApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TecnicoJpaRepository tecnicoRepository;
    @Autowired private ClubeJpaRepository clubeRepository;
    @Autowired private MensagemDiretoriaRepository mensagemRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ApplicationEventPublisher publisher;

    private TecnicoEntity tecnico;
    private String tokenTecnico;
    private String tokenAdmin;
    private ClubeEntity clube;
    private ClubeEntity adversario;

    @BeforeEach
    void preparar() {
        tecnico = salvarTecnico("Tec Diretoria", "tec.diretoria@teste.com", PerfilAcesso.TECNICO);
        tokenTecnico = gerarToken(tecnico);
        tokenAdmin = gerarToken(salvarTecnico("Admin Diretoria", "admin.diretoria@teste.com", PerfilAcesso.ADMIN));
        clube = novoClube("Clube do Tecnico", BigDecimal.ZERO);
        adversario = novoClube("Adversario", BigDecimal.ZERO);
    }

    @Test
    void rotasExigemPerfilTecnico() throws Exception {
        mockMvc.perform(get("/diretoria/metas")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/diretoria/metas").header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/diretoria/confianca").header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/diretoria/mensagens").header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/diretoria/mensagens/1/lida").header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/diretoria/clubes-disponiveis").header("Authorization", bearer(tokenAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/diretoria/clube").header("Authorization", bearer(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"clubeId\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void tecnicoSemClubeRecebeErroClaroNasConsultasDoClube() throws Exception {
        mockMvc.perform(get("/diretoria/metas").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/diretoria/confianca").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confiancaEMetasDoClubeAtual() throws Exception {
        vincular(clube);

        mockMvc.perform(get("/diretoria/confianca").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clubeId").value(clube.getId()))
                .andExpect(jsonPath("$.valor").value(20))
                .andExpect(jsonPath("$.faixa").value("NORMAL"))
                .andExpect(jsonPath("$.historico").isEmpty());
        mockMvc.perform(get("/diretoria/metas").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clubeNome").value("Clube do Tecnico"))
                .andExpect(jsonPath("$.campeonatos").isEmpty());
    }

    @Test
    void mensagensSaoDoTecnicoEPodemSerMarcadasComoLidas() throws Exception {
        MensagemDiretoriaEntity minha = mensagem(tecnico.getId(), "Minha");
        TecnicoEntity outro = salvarTecnico("Outro", "outro.diretoria@teste.com", PerfilAcesso.TECNICO);
        MensagemDiretoriaEntity alheia = mensagem(outro.getId(), "Alheia");

        mockMvc.perform(get("/diretoria/mensagens").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Minha"))
                .andExpect(jsonPath("$[0].lida").value(false));

        mockMvc.perform(patch("/diretoria/mensagens/{id}/lida", alheia.getId())
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/diretoria/mensagens/{id}/lida", minha.getId())
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lida").value(true));
        mockMvc.perform(get("/diretoria/mensagens").param("apenasNaoLidas", "true")
                        .header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void tecnicoDemitidoEscolheNovoClubeEntreAsOpcoesSemOClubeVetado() throws Exception {
        ClubeEntity livre = novoClube("Livre", BigDecimal.ZERO);
        ClubeEntity quebrado = novoClube("Quebrado", new BigDecimal("-1000000"));
        vincular(clube);

        mockMvc.perform(get("/diretoria/clubes-disponiveis").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        demitirPorGoleadas();

        assertThat(clubeRepository.findById(clube.getId()).orElseThrow().getTecnico()).isNull();
        mockMvc.perform(get("/diretoria/clubes-disponiveis").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].clubeId").value(quebrado.getId()))
                .andExpect(jsonPath("$[0].motivo").value("FINANCAS"));

        mockMvc.perform(post("/diretoria/clube").header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubeId\":" + livre.getId() + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/diretoria/clube").header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubeId\":" + quebrado.getId() + "}"))
                .andExpect(status().isOk());

        assertThat(clubeRepository.findById(quebrado.getId()).orElseThrow().getTecnico().getId())
                .isEqualTo(tecnico.getId());
        mockMvc.perform(get("/diretoria/clubes-disponiveis").header("Authorization", bearer(tokenTecnico)))
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void semClubeEmCriseOferecemSeOsClubesLivresExcetoOQueDemitiu() throws Exception {
        ClubeEntity livre = novoClube("Livre", BigDecimal.ZERO);
        vincular(clube);
        demitirPorGoleadas();

        mockMvc.perform(get("/diretoria/clubes-disponiveis").header("Authorization", bearer(tokenTecnico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.clubeId == " + clube.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.clubeId == " + livre.getId() + ")].motivo").value("LIVRE"));
    }

    @Test
    void escolhaSemDemissaoPendenteEhRecusada() throws Exception {
        ClubeEntity livre = novoClube("Livre", new BigDecimal("-1000000"));

        mockMvc.perform(post("/diretoria/clube").header("Authorization", bearer(tokenTecnico))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubeId\":" + livre.getId() + "}"))
                .andExpect(status().isBadRequest());
    }

    private void demitirPorGoleadas() {
        for (long id = 1; id <= 3; id++) {
            publisher.publishEvent(new PartidaFinalizadaEvent(900 + id, false, 1L,
                    clube.getId(), adversario.getId(), 0, 5));
        }
    }

    private void vincular(ClubeEntity alvo) {
        alvo.setTecnico(tecnico);
        clubeRepository.save(alvo);
        publisher.publishEvent(new TecnicoVinculadoEvent(tecnico.getId(), alvo.getId()));
    }

    private ClubeEntity novoClube(String nome, BigDecimal saldo) {
        ClubeEntity c = new ClubeEntity(nome, "SP", "Brasil");
        c.setSaldo(saldo);
        return clubeRepository.save(c);
    }

    private MensagemDiretoriaEntity mensagem(Long tecnicoId, String titulo) {
        MensagemDiretoriaEntity m = new MensagemDiretoriaEntity();
        m.setTecnicoId(tecnicoId);
        m.setTipo(TipoMensagemDiretoria.AVISO);
        m.setTitulo(titulo);
        m.setTexto("Texto " + titulo);
        return mensagemRepository.save(m);
    }

    private TecnicoEntity salvarTecnico(String nome, String email, PerfilAcesso perfil) {
        return tecnicoRepository.save(new TecnicoEntity(null, nome, email, passwordEncoder.encode("senha"), perfil));
    }

    private String gerarToken(TecnicoEntity t) {
        return jwtService.gerarTokenTecnico(new Tecnico(t.getId(), t.getNome(), t.getEmail(), t.getSenha(),
                t.getPerfil(), t.getVersaoToken()));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
