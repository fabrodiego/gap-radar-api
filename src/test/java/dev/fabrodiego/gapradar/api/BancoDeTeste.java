package dev.fabrodiego.gapradar.api;

import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Banco H2 em modo PostgreSQL, novo a cada chamada. O schema {@code coleta} (do collector) é uma fixture com a
 * tabela vaga do contrato; o schema {@code app} vem das migrations do Flyway, como em produção.
 */
public final class BancoDeTeste {

    private BancoDeTeste() {}

    public static DataSource novo() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1", "sa", "");
        try (var c = ds.getConnection(); var st = c.createStatement()) {
            st.execute("CREATE SCHEMA coleta");
            st.execute("""
                    CREATE TABLE coleta.vaga (
                      id TEXT PRIMARY KEY, fonte TEXT NOT NULL, titulo TEXT NOT NULL, empresa TEXT, cidade TEXT,
                      uf TEXT, modelo TEXT, url TEXT NOT NULL, descricao TEXT, publicada_em BIGINT,
                      coletada_em BIGINT NOT NULL, obrigatorias TEXT, desejaveis TEXT, segmento TEXT NOT NULL,
                      chave TEXT, tambem_em TEXT, aberta BOOLEAN NOT NULL DEFAULT TRUE, encerrada_em BIGINT,
                      conferida_em BIGINT)""");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        Flyway.configure().dataSource(ds).schemas("app").defaultSchema("app").load().migrate();
        return ds;
    }
}
