package com.futmaneger.infrastructure.persistence.jpa;

import com.futmaneger.domain.entity.PerfilAcesso;
import com.futmaneger.infrastructure.persistence.entity.TecnicoEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TecnicoJpaRepository extends JpaRepository<TecnicoEntity, Long> {

    Optional<TecnicoEntity> findByEmail(String email);

    Optional<TecnicoEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Optional<TecnicoEntity> findById(Long tecnicoId);

    boolean existsByPerfil(PerfilAcesso perfil);
}
