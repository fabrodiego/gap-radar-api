package dev.gutubir.radar.vaga;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class VagaRepository {

    private static final String SEP = "|";

    /** Outro site em que a mesma vaga apareceu. */
    public record OutroSite(String fonte, String url) {}

    /** Mudança de etapa da candidatura, com a data. */
    public record Etapa(Status status, Instant quando) {}

    private final JdbcClient jdbc;

    public VagaRepository(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
    }

    /**
     * @return true se a vaga era nova e foi gravada. A mesma vaga vinda de outro site não é gravada de novo:
     *     o link fica guardado na que já existe.
     */
    public boolean salvarSeNova(Vaga v) {
        if (buscar(v.id()).isPresent()) {
            return false;
        }
        Optional<Vaga> outra = parecida(v);
        if (outra.isPresent()) {
            adicionarOutroSite(outra.get().id(), v.fonte(), v.url());
            return false;
        }
        int n = jdbc.sql("""
                INSERT INTO vaga (id, fonte, titulo, empresa, cidade, uf, modelo, url, descricao,
                  publicada_em, coletada_em, obrigatorias, desejaveis, faixa, faltando, status, chave, segmento)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT DO NOTHING""")
                .params(v.id(), v.fonte(), v.titulo(), v.empresa(), v.cidade(), v.uf(), v.modelo(), v.url(),
                        v.descricao(), millis(v.publicadaEm()), millis(v.coletadaEm()), juntar(v.obrigatorias()),
                        juntar(v.desejaveis()), v.faixa() == null ? null : v.faixa().name(), juntar(v.faltando()),
                        v.status().name(), chaveOuVazia(v), segmentoDe(v))
                .update();
        return n > 0;
    }

    public void atualizar(Vaga v) {
        jdbc.sql("""
                UPDATE vaga SET titulo=?, empresa=?, cidade=?, uf=?, modelo=?, descricao=?, obrigatorias=?,
                  desejaveis=?, faixa=?, faltando=?, status=?, chave=?, segmento=? WHERE id=?""")
                .params(v.titulo(), v.empresa(), v.cidade(), v.uf(), v.modelo(), v.descricao(),
                        juntar(v.obrigatorias()), juntar(v.desejaveis()), v.faixa() == null ? null : v.faixa().name(),
                        juntar(v.faltando()), v.status().name(), chaveOuVazia(v), segmentoDe(v), v.id())
                .update();
    }

    public Optional<Vaga> buscar(String id) {
        return jdbc.sql("SELECT * FROM vaga WHERE id=?").param(id).query(this::mapear).optional();
    }

    /** Mais recentes primeiro. */
    public List<Vaga> listar() {
        return jdbc.sql("SELECT * FROM vaga ORDER BY coletada_em DESC, publicada_em DESC").query(this::mapear).list();
    }

    /** Só as vagas do segmento. */
    public List<Vaga> listar(Segmento segmento) {
        return jdbc.sql("SELECT * FROM vaga WHERE segmento=? ORDER BY coletada_em DESC, publicada_em DESC")
                .param(segmento.name()).query(this::mapear).list();
    }

    /** Quantas vagas há em cada segmento (os sem vaga ficam com 0). */
    public Map<Segmento, Long> contarPorSegmento() {
        Map<Segmento, Long> out = new java.util.EnumMap<>(Segmento.class);
        for (Segmento s : Segmento.values()) {
            out.put(s, 0L);
        }
        jdbc.sql("SELECT segmento, COUNT(*) AS n FROM vaga WHERE segmento IS NOT NULL GROUP BY segmento")
                .query((rs, i) -> {
                    out.put(Segmento.valueOf(rs.getString("segmento")), rs.getLong("n"));
                    return 0;
                }).list();
        return out;
    }

    public List<Vaga> coletadasEntre(Instant inicio, Instant fim) {
        return jdbc.sql("SELECT * FROM vaga WHERE coletada_em >= ? AND coletada_em < ? ORDER BY coletada_em")
                .params(inicio.toEpochMilli(), fim.toEpochMilli()).query(this::mapear).list();
    }

    /** Outra vaga já gravada com a mesma empresa e cargo (veio de outro site). */
    public Optional<Vaga> parecida(Vaga v) {
        String chave = ChaveVaga.de(v.empresa(), v.titulo());
        if (chave == null) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT * FROM vaga WHERE chave=? AND id<>? ORDER BY coletada_em LIMIT 1")
                .params(chave, v.id()).query(this::mapear).optional();
    }

    /** Os outros sites onde cada vaga apareceu, por id da vaga. */
    public Map<String, List<OutroSite>> outrosSites() {
        Map<String, List<OutroSite>> out = new HashMap<>();
        jdbc.sql("SELECT id, tambem_em FROM vaga WHERE tambem_em IS NOT NULL AND tambem_em <> ''")
                .query((rs, i) -> {
                    out.put(rs.getString("id"), lerOutrosSites(rs.getString("tambem_em")));
                    return 0;
                }).list();
        return out;
    }

    /** Registra a mudança de etapa com a data, para a linha do tempo da candidatura. */
    public void registrarEtapa(String id, Status status, Instant quando) {
        jdbc.sql("INSERT INTO etapa (vaga_id, status, quando) VALUES (?,?,?)")
                .params(id, status.name(), quando.toEpochMilli()).update();
    }

    public List<Etapa> etapas(String id) {
        return jdbc.sql("SELECT status, quando FROM etapa WHERE vaga_id=? ORDER BY quando").param(id)
                .query((rs, i) -> new Etapa(Status.valueOf(rs.getString("status")),
                        Instant.ofEpochMilli(rs.getLong("quando"))))
                .list();
    }

    /**
     * Vagas ainda não candidatadas (Nova ou Preparada) não conferidas desde {@code antesDe}: as nunca conferidas
     * primeiro, depois as conferidas há mais tempo.
     */
    public List<Vaga> paraConferir(Instant antesDe, int limite) {
        return jdbc.sql("""
                SELECT * FROM vaga WHERE status IN ('NOVA','PREPARADA') AND (conferida_em IS NULL OR conferida_em < ?)
                ORDER BY COALESCE(conferida_em, 0), coletada_em LIMIT ?""")
                .params(antesDe.toEpochMilli(), limite).query(this::mapear).list();
    }

    public void marcarConferida(String id, Instant quando) {
        jdbc.sql("UPDATE vaga SET conferida_em=? WHERE id=?").params(quando.toEpochMilli(), id).update();
    }

    /** Quando cada vaga mudou de etapa pela última vez. */
    public Map<String, Instant> ultimaMudancaDeEtapa() {
        Map<String, Instant> out = new HashMap<>();
        jdbc.sql("SELECT vaga_id, MAX(quando) AS q FROM etapa GROUP BY vaga_id").query((rs, i) -> {
            out.put(rs.getString("vaga_id"), Instant.ofEpochMilli(rs.getLong("q")));
            return 0;
        }).list();
        return out;
    }

    /** Muda quando chega vaga nova ou alguma muda de etapa: a tela compara e se atualiza sozinha. */
    public String versao() {
        return jdbc.sql("""
                SELECT CAST((SELECT COUNT(*) FROM vaga) AS VARCHAR) || '-'
                  || CAST((SELECT COALESCE(MAX(coletada_em), 0) FROM vaga) AS VARCHAR)
                  || '-' || CAST((SELECT COUNT(*) FROM etapa) AS VARCHAR)""").query(String.class).single();
    }

    private void adicionarOutroSite(String id, String fonte, String url) {
        String atual = jdbc.sql("SELECT COALESCE(tambem_em, '') FROM vaga WHERE id=?").param(id).query(String.class)
                .single();
        String propria = jdbc.sql("SELECT url FROM vaga WHERE id=?").param(id).query(String.class).single();
        if (url == null || url.equals(propria) || atual.contains(url)) {
            return;
        }
        String linha = fonte + " " + url;
        jdbc.sql("UPDATE vaga SET tambem_em=? WHERE id=?").params(atual.isBlank() ? linha : atual + "\n" + linha, id)
                .update();
    }

    private static List<OutroSite> lerOutrosSites(String texto) {
        return Arrays.stream(texto.split("\n")).map(String::strip).filter(x -> x.contains(" "))
                .map(x -> new OutroSite(x.substring(0, x.indexOf(' ')), x.substring(x.indexOf(' ') + 1)))
                .toList();
    }

    private Vaga mapear(ResultSet rs, int i) throws SQLException {
        long pub = rs.getLong("publicada_em");
        boolean pubNull = rs.wasNull();
        String faixa = rs.getString("faixa");
        return new Vaga(rs.getString("id"), rs.getString("fonte"), rs.getString("titulo"), rs.getString("empresa"),
                rs.getString("cidade"), rs.getString("uf"), rs.getString("modelo"), rs.getString("url"),
                rs.getString("descricao"), pubNull ? null : Instant.ofEpochMilli(pub),
                Instant.ofEpochMilli(rs.getLong("coletada_em")), separar(rs.getString("obrigatorias")),
                separar(rs.getString("desejaveis")), faixa == null ? null : Faixa.valueOf(faixa),
                separar(rs.getString("faltando")), Status.valueOf(rs.getString("status")));
    }

    private static String segmentoDe(Vaga v) {
        return SegmentoClassifier.classificar(v.titulo(), v.descricao()).name();
    }

    private static String chaveOuVazia(Vaga v) {
        String c = ChaveVaga.de(v.empresa(), v.titulo());
        return c == null ? "" : c;
    }

    private static Long millis(Instant i) {
        return i == null ? null : i.toEpochMilli();
    }

    private static String juntar(List<String> l) {
        return String.join(SEP, l);
    }

    private static List<String> separar(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        return Arrays.asList(s.split("\\" + SEP));
    }
}
