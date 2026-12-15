package dev.fabrodiego.gapradar.api.vaga;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * As vagas ficam em {@code coleta.vaga} (do collector): aqui só leitura. O que é do usuário (situação, etapas)
 * fica no schema {@code app}. Sem linha em vaga_situacao a vaga é NOVA.
 */
@Repository
public class VagaRepository {

    /** Outro site em que a mesma vaga apareceu. */
    public record OutroSite(String fonte, String url) {}

    /** Mudança de etapa da candidatura, com a data. */
    public record Etapa(Status status, Instant quando) {}

    private static final String SELECT = """
            SELECT v.id, v.fonte, v.titulo, v.empresa, v.cidade, v.uf, v.modelo, v.url, v.descricao, v.publicada_em,
              v.coletada_em, v.segmento, v.aberta, s.status AS situacao
            FROM coleta.vaga v LEFT JOIN app.vaga_situacao s ON s.vaga_id = v.id""";
    private static final String ORDEM = " ORDER BY v.coletada_em DESC, v.publicada_em DESC";
    /** Quem já se candidatou continua na lista mesmo se a empresa tirar a vaga do ar. */
    private static final String EM_CANDIDATURA = "s.status IN ('CANDIDATADO','TESTE','ENTREVISTA','PROPOSTA','RECUSADO')";

    private final JdbcClient jdbc;
    private final UnaryOperator<List<Vaga>> classificar;

    @Autowired
    public VagaRepository(DataSource dataSource, ClassificadorDeVaga classificador) {
        this.jdbc = JdbcClient.create(dataSource);
        this.classificar = classificador::aplicar;
    }

    /** Sem classificação por perfil (faixa e faltando vazios): para os testes. */
    public VagaRepository(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
        this.classificar = l -> l;
    }

    public Optional<Vaga> buscar(String id) {
        return jdbc.sql(SELECT + " WHERE v.id=?").param(id).query(this::mapear).optional().map(
                v -> classificar.apply(List.of(v)).get(0));
    }

    /** Todas, as encerradas também. Mais recentes primeiro. */
    public List<Vaga> listar() {
        return classificar.apply(jdbc.sql(SELECT + ORDEM).query(this::mapear).list());
    }

    /**
     * O feed: só as abertas (e as que você já se candidatou), a menos que {@code encerradas}.
     * {@code segmento} null traz todos.
     */
    public List<Vaga> listarFeed(Segmento segmento, boolean encerradas) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        if (!encerradas) {
            sql.append(" AND (v.aberta OR ").append(EM_CANDIDATURA).append(")");
        }
        if (segmento != null) {
            sql.append(" AND v.segmento = ?");
        }
        sql.append(ORDEM);
        var q = jdbc.sql(sql.toString());
        if (segmento != null) {
            q = q.param(segmento.name());
        }
        return classificar.apply(q.query(this::mapear).list());
    }

    /** Quantas vagas abertas há em cada segmento (os sem vaga ficam com 0). */
    public Map<Segmento, Long> contarPorSegmento() {
        Map<Segmento, Long> out = new EnumMap<>(Segmento.class);
        for (Segmento s : Segmento.values()) {
            out.put(s, 0L);
        }
        jdbc.sql("SELECT segmento, COUNT(*) AS n FROM coleta.vaga WHERE aberta GROUP BY segmento").query((rs, i) -> {
            out.put(Segmento.valueOf(rs.getString("segmento")), rs.getLong("n"));
            return 0;
        }).list();
        return out;
    }

    public List<Vaga> coletadasEntre(Instant inicio, Instant fim) {
        return classificar.apply(jdbc.sql(SELECT + " WHERE v.coletada_em >= ? AND v.coletada_em < ? ORDER BY v.coletada_em")
                .params(inicio.toEpochMilli(), fim.toEpochMilli()).query(this::mapear).list());
    }

    /** Define a situação da vaga (cria ou troca a linha em app.vaga_situacao). */
    public void definirStatus(String id, Status status) {
        int n = jdbc.sql("UPDATE app.vaga_situacao SET status=?, atualizado_em=? WHERE vaga_id=?")
                .params(status.name(), Instant.now().toEpochMilli(), id).update();
        if (n == 0) {
            jdbc.sql("INSERT INTO app.vaga_situacao (vaga_id, status, atualizado_em) VALUES (?,?,?)")
                    .params(id, status.name(), Instant.now().toEpochMilli()).update();
        }
    }

    /** Os outros sites onde cada vaga apareceu, por id da vaga. */
    public Map<String, List<OutroSite>> outrosSites() {
        Map<String, List<OutroSite>> out = new HashMap<>();
        jdbc.sql("SELECT id, tambem_em FROM coleta.vaga WHERE tambem_em IS NOT NULL AND tambem_em <> ''")
                .query((rs, i) -> {
                    out.put(rs.getString("id"), lerOutrosSites(rs.getString("tambem_em")));
                    return 0;
                }).list();
        return out;
    }

    /** Registra a mudança de etapa com a data, para a linha do tempo da candidatura. */
    public void registrarEtapa(String id, Status status, Instant quando) {
        jdbc.sql("INSERT INTO app.etapa (vaga_id, status, quando) VALUES (?,?,?)")
                .params(id, status.name(), quando.toEpochMilli()).update();
    }

    public List<Etapa> etapas(String id) {
        return jdbc.sql("SELECT status, quando FROM app.etapa WHERE vaga_id=? ORDER BY quando").param(id)
                .query((rs, i) -> new Etapa(Status.valueOf(rs.getString("status")),
                        Instant.ofEpochMilli(rs.getLong("quando"))))
                .list();
    }

    /** Quando cada vaga mudou de etapa pela última vez. */
    public Map<String, Instant> ultimaMudancaDeEtapa() {
        Map<String, Instant> out = new HashMap<>();
        jdbc.sql("SELECT vaga_id, MAX(quando) AS q FROM app.etapa GROUP BY vaga_id").query((rs, i) -> {
            out.put(rs.getString("vaga_id"), Instant.ofEpochMilli(rs.getLong("q")));
            return 0;
        }).list();
        return out;
    }

    /** Muda quando chega vaga nova, uma é encerrada ou alguma muda de etapa: a tela compara e se atualiza sozinha. */
    public String versao() {
        return jdbc.sql("""
                SELECT CAST((SELECT COUNT(*) FROM coleta.vaga) AS VARCHAR) || '-'
                  || CAST((SELECT COALESCE(MAX(coletada_em), 0) FROM coleta.vaga) AS VARCHAR)
                  || '-' || CAST((SELECT COUNT(*) FROM coleta.vaga WHERE aberta) AS VARCHAR)
                  || '-' || CAST((SELECT COUNT(*) FROM app.etapa) AS VARCHAR)""").query(String.class).single();
    }

    private static List<OutroSite> lerOutrosSites(String texto) {
        return Arrays.stream(texto.split("\n")).map(String::strip).filter(x -> x.contains(" "))
                .map(x -> new OutroSite(x.substring(0, x.indexOf(' ')), x.substring(x.indexOf(' ') + 1)))
                .toList();
    }

    private Vaga mapear(ResultSet rs, int i) throws SQLException {
        long pub = rs.getLong("publicada_em");
        boolean pubNull = rs.wasNull();
        boolean aberta = rs.getBoolean("aberta");
        String situacao = rs.getString("situacao");
        Status status = situacao == null ? Status.NOVA : Status.valueOf(situacao);
        if (!aberta && (status == Status.NOVA || status == Status.PREPARADA)) {
            status = Status.ENCERRADA;
        }
        return new Vaga(rs.getString("id"), rs.getString("fonte"), rs.getString("titulo"), rs.getString("empresa"),
                rs.getString("cidade"), rs.getString("uf"), rs.getString("modelo"), rs.getString("url"),
                rs.getString("descricao"), pubNull ? null : Instant.ofEpochMilli(pub),
                Instant.ofEpochMilli(rs.getLong("coletada_em")), List.of(), List.of(), null, List.of(), status,
                Segmento.valueOf(rs.getString("segmento")), aberta);
    }
}
