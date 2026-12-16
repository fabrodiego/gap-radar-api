package dev.fabrodiego.gapradar.api.mercado;

import static org.assertj.core.api.Assertions.assertThat;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class MercadoServiceTest {

    static final Instant AGORA = Instant.parse("2026-12-16T12:00:00Z");
    static final Instant OUT = Instant.parse("2026-10-20T12:00:00Z");
    static final Instant NOV = Instant.parse("2026-11-20T12:00:00Z");
    static final Instant DEZ = Instant.parse("2026-12-10T12:00:00Z");

    DataSource ds;
    MercadoService mercado;

    @BeforeEach
    void abrir() {
        ds = BancoDeTeste.novo();
        mercado = new MercadoService(ds);
        req("a", "Java", "OBRIGATORIA", "PROGRAMACAO", NOV);
        req("a", "Docker", "DESEJAVEL", "PROGRAMACAO", NOV);
        req("b", "Java", "OBRIGATORIA", "PROGRAMACAO", DEZ);
        req("b", "Java", "DESEJAVEL", "PROGRAMACAO", DEZ); // mesma vaga: conta uma vez
        req("c", "SQL", "OBRIGATORIA", "DADOS", DEZ);
        req("c", "Python", "DESEJAVEL", "DADOS", DEZ);
        req("d", "SQL", "OBRIGATORIA", "DADOS", OUT);
        req("velha", "Cobol", "OBRIGATORIA", "PROGRAMACAO", Instant.parse("2025-01-01T00:00:00Z"));
    }

    void req(String vaga, String skill, String tipo, String segmento, Instant visto) {
        JdbcClient.create(ds).sql("""
                INSERT INTO coleta.requisito (vaga_id, skill, tipo, segmento, visto_em) VALUES (?,?,?,?,?)""")
                .params(vaga, skill, tipo, segmento, visto.toEpochMilli()).update();
    }

    @Test
    void serieMensalDeTodosOsSegmentos() {
        var t = mercado.tendencia(3, null, 10, AGORA);
        assertThat(t.disponivel()).isTrue();
        assertThat(t.meses()).containsExactly("2026-10", "2026-11", "2026-12");
        assertThat(t.vagasPorMes()).containsExactly(1L, 1L, 2L);
        assertThat(t.skills()).extracting(MercadoService.SkillMes::skill)
                .containsExactly("Java", "SQL", "Docker", "Python");
        var java = t.skills().get(0);
        assertThat(java.vagas()).isEqualTo(2);
        assertThat(java.obrigatoria()).isEqualTo(2);
        assertThat(java.porMes()).containsExactly(0L, 1L, 1L);
    }

    @Test
    void recortePorSegmentoEMapaDeTodosOsSegmentos() {
        var t = mercado.tendencia(3, Segmento.DADOS, 10, AGORA);
        assertThat(t.segmento()).isEqualTo(Segmento.DADOS);
        assertThat(t.skills()).extracting(MercadoService.SkillMes::skill).containsExactly("SQL", "Python");
        assertThat(t.skills().get(0).porMes()).containsExactly(1L, 0L, 1L);
        assertThat(t.porSegmento()).containsOnlyKeys(Segmento.PROGRAMACAO, Segmento.DADOS);
        assertThat(t.porSegmento().get(Segmento.PROGRAMACAO)).extracting(MercadoService.SkillTotal::skill)
                .containsExactly("Java", "Docker");
    }

    @Test
    void topLimitaASerie() {
        assertThat(mercado.tendencia(3, null, 1, AGORA).skills()).hasSize(1);
    }

    @Test
    void semArquivoDeRequisitosRespondeIndisponivel() {
        var semTabela = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        var t = new MercadoService(semTabela).tendencia(2, null, 10, AGORA);
        assertThat(t.disponivel()).isFalse();
        assertThat(t.meses()).hasSize(2);
        assertThat(t.vagasPorMes()).containsExactly(0L, 0L);
        assertThat(t.skills()).isEqualTo(List.of());
    }
}
