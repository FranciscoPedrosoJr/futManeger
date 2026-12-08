package com.futmaneger.classificacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.futmaneger.application.dto.CadastrarCotaEstadualRequestDTO;
import com.futmaneger.application.usecase.campeonato.GerenciarCotaEstadualUseCase;
import com.futmaneger.application.usecase.campeonato.ResolverParticipantesPorCotasService;
import com.futmaneger.infrastructure.persistence.entity.AbrangenciaCampeonato;
import com.futmaneger.infrastructure.persistence.entity.CampeonatoEntity;
import com.futmaneger.infrastructure.persistence.entity.ClubeEntity;
import com.futmaneger.infrastructure.persistence.jpa.CampeonatoRepository;
import com.futmaneger.infrastructure.persistence.jpa.ClubeJpaRepository;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb_cotas;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CotaEstadualIntegrationTest {

    @Autowired
    private ClubeJpaRepository clubeRepository;
    @Autowired
    private CampeonatoRepository campeonatoRepository;
    @Autowired
    private GerenciarCotaEstadualUseCase cotaUseCase;
    @Autowired
    private ResolverParticipantesPorCotasService resolverPorCotas;

    @Test
    void cotaEstadualAplicaRepasseQuandoClubeJaClassificado() {
        ClubeEntity sp1 = clubeRepository.save(new ClubeEntity("SP1", "SP", "Brasil"));
        ClubeEntity sp2 = clubeRepository.save(new ClubeEntity("SP2", "SP", "Brasil"));
        ClubeEntity sp3 = clubeRepository.save(new ClubeEntity("SP3", "SP", "Brasil"));
        clubeRepository.save(new ClubeEntity("RJ1", "RJ", "Brasil"));

        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Nacional");
        copa.setPais("Brasil");
        copa.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        copa.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        copa.setQuantidadeClubes(2);
        copa = campeonatoRepository.save(copa);

        cotaUseCase.cadastrar(new CadastrarCotaEstadualRequestDTO(copa.getId(), "SP", 2, null));

        List<ClubeEntity> semRepasse = resolverPorCotas.resolver(copa, Set.of());
        assertThat(semRepasse).hasSize(2);
        assertThat(semRepasse).extracting(ClubeEntity::getNome)
                .containsExactlyInAnyOrder("SP1", "SP2");

        List<ClubeEntity> comRepasse = resolverPorCotas.resolver(copa, Set.of(sp1.getId()));
        assertThat(comRepasse).extracting(ClubeEntity::getNome)
                .containsExactlyInAnyOrder("SP2", "SP3");
    }

    @Test
    void cotaRedistribuiVagasQuandoEstadoNaoTemClubesSuficientes() {
        clubeRepository.save(new ClubeEntity("SP1", "SP", "Brasil"));
        clubeRepository.save(new ClubeEntity("SP2", "SP", "Brasil"));
        clubeRepository.save(new ClubeEntity("SP3", "SP", "Brasil"));
        clubeRepository.save(new ClubeEntity("RJ1", "RJ", "Brasil"));

        CampeonatoEntity copa = new CampeonatoEntity();
        copa.setNome("Copa Redistribuicao");
        copa.setPais("Brasil");
        copa.setAbrangencia(AbrangenciaCampeonato.COPA_NACIONAL);
        copa.setTipo(CampeonatoEntity.TipoCampeonato.MATA_MATA);
        copa.setQuantidadeClubes(4);
        copa = campeonatoRepository.save(copa);

        cotaUseCase.cadastrar(new CadastrarCotaEstadualRequestDTO(copa.getId(), "SP", 2, null));
        cotaUseCase.cadastrar(new CadastrarCotaEstadualRequestDTO(copa.getId(), "RJ", 2, null));

        List<ClubeEntity> resultado = resolverPorCotas.resolver(copa, Set.of());

        assertThat(resultado).hasSize(4);
        assertThat(resultado).extracting(ClubeEntity::getNome)
                .containsExactlyInAnyOrder("SP1", "SP2", "SP3", "RJ1");
    }
}
