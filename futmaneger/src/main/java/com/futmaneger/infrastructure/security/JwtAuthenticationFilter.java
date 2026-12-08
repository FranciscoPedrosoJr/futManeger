package com.futmaneger.infrastructure.security;

import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final TecnicoJpaRepository tecnicoRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            TecnicoJpaRepository tecnicoRepository
    ) {
        this.jwtService = jwtService;
        this.tecnicoRepository = tecnicoRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Optional<String> token = extrairToken(request);
        if (token.isEmpty() || SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        jwtService.extrairDados(token.get())
                .flatMap(this::carregarUsuarioAtual)
                .ifPresent(usuario -> autenticar(request, usuario));
        filterChain.doFilter(request, response);
    }

    private Optional<String> extrairToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        return Optional.of(authorization.substring(BEARER_PREFIX.length()));
    }

    private Optional<UsuarioAutenticado> carregarUsuarioAtual(DadosToken dadosToken) {
        return tecnicoRepository.findById(dadosToken.tecnicoId())
                .filter(tecnico -> versaoConfere(tecnico, dadosToken))
                .map(tecnico -> new UsuarioAutenticado(
                        tecnico.getId(),
                        tecnico.getEmail(),
                        tecnico.getPerfil()
                ));
    }

    private boolean versaoConfere(TecnicoEntity tecnico, DadosToken dadosToken) {
        return tecnico.getVersaoToken() == dadosToken.versaoToken();
    }

    private void autenticar(HttpServletRequest request, UsuarioAutenticado usuario) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                usuario,
                null,
                usuario.getAuthorities()
        );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
