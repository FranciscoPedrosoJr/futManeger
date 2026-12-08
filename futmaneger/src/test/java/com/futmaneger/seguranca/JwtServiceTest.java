package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.domain.entity.Tecnico;
import com.futmaneger.infrastructure.security.DadosToken;
import com.futmaneger.infrastructure.security.JwtProperties;
import com.futmaneger.infrastructure.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String SEGREDO_PRINCIPAL = "0123456789abcdef0123456789abcdef";
    private static final String SEGREDO_ALTERNATIVO = "abcdef0123456789abcdef0123456789";

    @Test
    void geraTokenComIdEVersaoDeAutenticacao() {
        JwtService jwtService = new JwtService(criarProperties(SEGREDO_PRINCIPAL));
        Tecnico tecnico = new Tecnico(
                42L,
                "Administrador",
                "admin@teste.com",
                "hash",
                PerfilAcesso.ADMIN,
                7L
        );

        String token = jwtService.gerarTokenTecnico(tecnico);
        DadosToken dadosToken = jwtService.extrairDados(token).orElseThrow();

        assertThat(dadosToken.tecnicoId()).isEqualTo(42L);
        assertThat(dadosToken.versaoToken()).isEqualTo(7L);
    }

    @Test
    void recusaTokenAssinadoComOutroSegredo() {
        JwtService emissor = new JwtService(criarProperties(SEGREDO_PRINCIPAL));
        JwtService validador = new JwtService(criarProperties(SEGREDO_ALTERNATIVO));
        Tecnico tecnico = new Tecnico(1L, "Técnico", "tecnico@teste.com", "hash");

        String token = emissor.gerarTokenTecnico(tecnico);

        assertThat(validador.extrairDados(token)).isEmpty();
    }

    @Test
    void recusaTokenExpirado() {
        JwtProperties properties = criarProperties(SEGREDO_PRINCIPAL);
        JwtService jwtService = new JwtService(properties);
        byte[] secret = Base64.getDecoder().decode(properties.getSecret());
        Instant agora = Instant.now();
        String tokenExpirado = Jwts.builder()
                .setSubject("1")
                .claim("ver", 0L)
                .setIssuedAt(Date.from(agora.minusSeconds(60)))
                .setExpiration(Date.from(agora.minusSeconds(1)))
                .signWith(Keys.hmacShaKeyFor(secret), SignatureAlgorithm.HS256)
                .compact();

        assertThat(jwtService.extrairDados(tokenExpirado)).isEmpty();
    }

    @Test
    void recusaTokenSemVersaoDeAutenticacao() {
        JwtProperties properties = criarProperties(SEGREDO_PRINCIPAL);
        JwtService jwtService = new JwtService(properties);
        byte[] secret = Base64.getDecoder().decode(properties.getSecret());
        String tokenLegado = Jwts.builder()
                .setSubject("1")
                .setIssuedAt(new Date())
                .setExpiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(secret), SignatureAlgorithm.HS256)
                .compact();

        assertThat(jwtService.extrairDados(tokenLegado)).isEmpty();
    }

    @Test
    void exigeSegredoBase64ComPeloMenosTrintaEDoisBytes() {
        JwtProperties ausente = new JwtProperties();
        JwtProperties formatoInvalido = new JwtProperties();
        formatoInvalido.setSecret("não-é-base64");
        JwtProperties curto = criarProperties("segredo-curto");

        assertThatThrownBy(() -> new JwtService(ausente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FUTMANEGER_SECURITY_JWT_SECRET");
        assertThatThrownBy(() -> new JwtService(formatoInvalido))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Base64");
        assertThatThrownBy(() -> new JwtService(curto))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void exigeDuracaoDeTokenPositiva() {
        JwtProperties properties = criarProperties(SEGREDO_PRINCIPAL);
        properties.setExpiration(Duration.ZERO);

        assertThatThrownBy(() -> new JwtService(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("precisa ser positiva");
    }

    private JwtProperties criarProperties(String secret) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(Base64.getEncoder().encodeToString(secret.getBytes(StandardCharsets.UTF_8)));
        properties.setExpiration(Duration.ofHours(1));
        return properties;
    }
}
