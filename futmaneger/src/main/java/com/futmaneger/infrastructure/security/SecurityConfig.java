package com.futmaneger.infrastructure.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    private static final String ADMIN = "ADMIN";
    private static final String TECNICO = "TECNICO";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/auth/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/swagger",
                                "/api-docs/**"
                        ).permitAll()
                        .requestMatchers("/h2-console/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/buscar/tecnicos").hasRole(ADMIN)
                        .requestMatchers("/financeiro/clubes/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/vinculo/meu-clube").authenticated()
                        .requestMatchers(
                                "/cadastrar/**",
                                "/editar/**",
                                "/excluir/**",
                                "/simulacoes",
                                "/simulacoes/**",
                                "/vinculo/**"
                        ).hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/paises").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/cotas-estaduais", "/cotas-estaduais/**")
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/cotas-estaduais/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/fases-campeonato", "/fases-campeonato/**")
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/fases-campeonato/**").hasRole(ADMIN)
                        .requestMatchers(
                                HttpMethod.POST,
                                "/vinculos-classificacao",
                                "/vinculos-classificacao/**"
                        ).hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/vinculos-classificacao/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/temporadas").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/temporadas/*/campeonatos/**").hasRole(ADMIN)
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/temporadas/*/iniciar",
                                "/temporadas/*/finalizar"
                        ).hasRole(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/buscar/clubes").authenticated()
                        .requestMatchers(HttpMethod.POST, "/buscar/jogadores").authenticated()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/buscar/edicao/*/partidas-mata-mata",
                                "/buscar/buscar-tabela/edicao/*",
                                "/buscar/campeoes",
                                "/buscar/clube/*/jogadores",
                                "/buscar/campeonatos",
                                "/buscar/rodadas-nao-finalizadas",
                                "/buscar/edicoes/*/rodadas"
                        ).authenticated()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/temporadas",
                                "/temporadas/*",
                                "/temporadas/*/calendario",
                                "/temporadas/*/calendario/proximo"
                        ).authenticated()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/temporadas/*/avancar",
                                "/temporadas/*/calendario/eventos/*/simular"
                        ).authenticated()
                        .requestMatchers(HttpMethod.POST, "/escalacao", "/escalacao/teste")
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, "/escalacao/disponibilidade")
                        .authenticated()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/transferencias/comprar",
                                "/transferencias/jogadores/*/vender"
                        ).authenticated()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/financeiro/meu-clube",
                                "/financeiro/meu-clube/extrato",
                                "/paises",
                                "/vinculos-classificacao",
                                "/vinculos-classificacao/campeonatos/*",
                                "/cotas-estaduais/campeonatos/*",
                                "/fases-campeonato/campeonatos/*"
                        ).authenticated()
                        .requestMatchers("/diretoria/**").hasRole(TECNICO)
                        .anyRequest().denyAll()
                )
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED))
                        .accessDeniedHandler((request, response, exception) ->
                                response.sendError(HttpServletResponse.SC_FORBIDDEN))
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
