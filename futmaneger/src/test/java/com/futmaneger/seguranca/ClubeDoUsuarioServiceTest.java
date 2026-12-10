package com.futmaneger.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.futmaneger.application.exception.DadosInvalidosException;
import com.futmaneger.application.usecase.auth.ClubeDoUsuarioService;
import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import com.futmaneger.infrastructure.persistence.jpa.TecnicoJpaRepository;
import com.futmaneger.infrastructure.security.UsuarioAutenticado;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class ClubeDoUsuarioServiceTest {
    @Mock
    private TecnicoJpaRepository tecnicoRepository;

    @Mock
    private ClubeJpaRepository clubeRepository;

    private ClubeDoUsuarioService service;

    @BeforeEach
    void configurar() {
        service = new ClubeDoUsuarioService(tecnicoRepository, clubeRepository);
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void buscaClubePeloIdAssinadoNoToken() {
        ClubeEntity clube = new ClubeEntity("Clube", "SP", "Brasil");
        clube.setId(10L);
        autenticar(7L);
        when(clubeRepository.findByTecnico_Id(7L)).thenReturn(Optional.of(clube));

        Optional<ClubeEntity> resultado = service.obterClubeDoUsuarioAutenticado();

        assertThat(resultado).contains(clube);
        verify(clubeRepository).findByTecnico_Id(7L);
        verify(tecnicoRepository, never()).findByEmail("tecnico@teste.com");
    }

    @Test
    void retornaVazioSemUsuarioAutenticado() {
        assertThat(service.obterClubeDoUsuarioAutenticado()).isEmpty();
    }

    @Test
    void exigeVinculoQuandoOperacaoPrecisaDoClube() {
        autenticar(7L);
        when(clubeRepository.findByTecnico_Id(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(service::obterClubeObrigatorio)
                .isInstanceOf(DadosInvalidosException.class)
                .hasMessageContaining("não possui clube");
    }

    private void autenticar(Long tecnicoId) {
        UsuarioAutenticado usuario = new UsuarioAutenticado(
                tecnicoId,
                "tecnico@teste.com",
                PerfilAcesso.TECNICO
        );
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                usuario,
                null,
                usuario.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
