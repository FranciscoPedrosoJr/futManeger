package com.futmaneger.infrastructure.config;

import com.futmaneger.domain.entity.PosicaoJogador;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Converte posições gravadas antes da padronização para o vocabulário canônico.
 * Só altera valores inequívocos; os demais são registrados no log para revisão
 * manual e continuam aparecendo como posição desconhecida na disponibilidade.
 * A migração é idempotente e cada atualização é independente das outras.
 */
@Component
public class NormalizarPosicoesJogadoresMigration implements ApplicationRunner {
    private static final Logger LOG =
            LoggerFactory.getLogger(NormalizarPosicoesJogadoresMigration.class);

    private record JogadorPosicao(Long id, String posicao) {
    }

    private final JdbcTemplate jdbcTemplate;

    public NormalizarPosicoesJogadoresMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            executar();
        } catch (DataAccessException exception) {
            LOG.warn("Não foi possível padronizar as posições dos jogadores: {}",
                    exception.getMessage());
        }
    }

    public void executar() {
        List<JogadorPosicao> jogadores = jdbcTemplate.query(
                "SELECT id, posicao FROM jogadores",
                (rs, linha) -> new JogadorPosicao(rs.getLong("id"), rs.getString("posicao")));
        int atualizados = 0;
        Map<String, Integer> naoConvertidas = new TreeMap<>();

        for (JogadorPosicao jogador : jogadores) {
            var canonica = PosicaoJogador.deLegado(jogador.posicao());
            if (canonica.isEmpty()) {
                naoConvertidas.merge(
                        jogador.posicao() == null ? "<sem posição>" : jogador.posicao(),
                        1, Integer::sum);
                continue;
            }
            if (!Objects.equals(canonica.get().name(), jogador.posicao())) {
                jdbcTemplate.update(
                        "UPDATE jogadores SET posicao = ? WHERE id = ?",
                        canonica.get().name(), jogador.id());
                atualizados++;
            }
        }

        if (atualizados > 0) {
            LOG.info("Posições de {} jogadores foram padronizadas", atualizados);
        }
        if (!naoConvertidas.isEmpty()) {
            LOG.warn("Jogadores com posição fora do padrão precisam de revisão manual: {}",
                    naoConvertidas);
        }
    }
}