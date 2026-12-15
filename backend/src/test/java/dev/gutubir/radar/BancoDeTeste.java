package dev.gutubir.radar;

import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Banco H2 em modo PostgreSQL, novo a cada chamada, com as migrations do Flyway aplicadas. */
public final class BancoDeTeste {

    private BancoDeTeste() {}

    public static DataSource novo() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1", "sa", "");
        Flyway.configure().dataSource(ds).load().migrate();
        return ds;
    }
}
