package com.futmaneger.infrastructure.security;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.domain.entity.Tecnico;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import java.security.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROLE = "role";
    private static final int TAMANHO_MINIMO_SEGREDO_BYTES = 32;

    private final Key signingKey;
    private final Duration expiration;

    public JwtService(JwtProperties properties) {
        this.signingKey = criarChave(properties.getSecret());
        this.expiration = validarExpiracao(properties.getExpiration());
    }

    public String gerarTokenTecnico(Tecnico tecnico) {
        if (tecnico.getId() == null) {
            throw new IllegalArgumentException("O técnico precisa estar salvo antes da geração do token");
        }

        Instant emitidoEm = Instant.now();
        Instant expiraEm = emitidoEm.plus(expiration);
        return Jwts.builder()
                .setSubject(tecnico.getId().toString())
                .claim(CLAIM_EMAIL, tecnico.getEmail())
                .claim(CLAIM_ROLE, tecnico.getPerfil().name())
                .setIssuedAt(Date.from(emitidoEm))
                .setExpiration(Date.from(expiraEm))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public Optional<UsuarioAutenticado> extrairUsuario(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(signingKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return criarUsuario(claims);
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private Optional<UsuarioAutenticado> criarUsuario(Claims claims) {
        String tecnicoId = claims.getSubject();
        String email = claims.get(CLAIM_EMAIL, String.class);
        String role = claims.get(CLAIM_ROLE, String.class);
        if (tecnicoId == null || email == null || role == null) {
            return Optional.empty();
        }

        PerfilAcesso perfil = PerfilAcesso.valueOf(role);
        return Optional.of(new UsuarioAutenticado(Long.valueOf(tecnicoId), email, perfil));
    }

    private Key criarChave(String secret) {
        if (secret == null || secret.isBlank()) {
            throw configuracaoInvalida();
        }

        byte[] secretBytes;
        try {
            secretBytes = Decoders.BASE64.decode(secret);
        } catch (DecodingException exception) {
            throw configuracaoInvalida(exception);
        }

        if (secretBytes.length < TAMANHO_MINIMO_SEGREDO_BYTES) {
            throw configuracaoInvalida();
        }
        return Keys.hmacShaKeyFor(secretBytes);
    }

    private Duration validarExpiracao(Duration duracao) {
        if (duracao == null || duracao.isZero() || duracao.isNegative()) {
            throw new IllegalStateException("A duração configurada para o JWT precisa ser positiva");
        }
        return duracao;
    }

    private IllegalStateException configuracaoInvalida() {
        return new IllegalStateException(
                "Defina FUTMANEGER_SECURITY_JWT_SECRET em Base64 com pelo menos 32 bytes"
        );
    }

    private IllegalStateException configuracaoInvalida(DecodingException cause) {
        return new IllegalStateException(
                "Defina FUTMANEGER_SECURITY_JWT_SECRET em Base64 com pelo menos 32 bytes",
                cause
        );
    }
}
