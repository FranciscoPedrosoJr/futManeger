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
                        .anyRequest().authenticated()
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
