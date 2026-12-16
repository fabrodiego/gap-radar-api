package dev.fabrodiego.gapradar.api.mercado;

import dev.fabrodiego.gapradar.api.vaga.Segmento;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * O que o mercado pede e como muda: lê o arquivo de requisitos do collector ({@code coleta.requisito}), que guarda
 * cada skill de cada vaga mesmo depois que a vaga sai do ar. Conta vagas distintas por skill, mês e segmento.
 */
@Service
public class MercadoService {

    static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    static final int MAX_MESES = 24;
    static final int MAX_TOP = 30;

    private static final Logger log = LoggerFactory.getLogger(MercadoService.class);

    /** Uma skill no período: em quantas vagas apareceu no total e mês a mês (na ordem de {@code meses}). */
    public record SkillMes(String skill, long vagas, long obrigatoria, List<Long> porMes) {}

    public record SkillTotal(String skill, long vagas) {}

    /**
     * @param disponivel false quando o arquivo de requisitos ainda não existe ou não pode ser lido
     * @param vagasPorMes vagas distintas com algum requisito, mês a mês
     * @param porSegmento top skills de cada segmento no período inteiro
     */
    public record Tendencia(boolean disponivel, Segmento segmento, List<String> meses, List<Long> vagasPorMes,
            List<SkillMes> skills, Map<Segmento, List<SkillTotal>> porSegmento) {}

    record Linha(String vagaId, String skill, String tipo, Segmento segmento, Instant vistoEm) {}

    private final JdbcClient jdbc;

    public MercadoService(DataSource ds) {
        this.jdbc = JdbcClient.create(ds);
    }

    public Tendencia tendencia(int meses, Segmento segmento, int top) {
        return tendencia(meses, segmento, top, Instant.now());
    }

    Tendencia tendencia(int meses, Segmento segmento, int top, Instant agora) {
        int n = Math.max(1, Math.min(meses, MAX_MESES));
        int t = Math.max(1, Math.min(top, MAX_TOP));
        YearMonth atual = YearMonth.from(agora.atZone(ZONA));
        YearMonth primeiro = atual.minusMonths(n - 1L);
        List<String> rotulos = new ArrayList<>();
        for (YearMonth m = primeiro; !m.isAfter(atual); m = m.plusMonths(1)) {
            rotulos.add(m.toString());
        }
        Instant inicio = primeiro.atDay(1).atStartOfDay(ZONA).toInstant();

        List<Linha> linhas;
        try {
            linhas = jdbc.sql("""
                    SELECT vaga_id, skill, tipo, segmento, visto_em FROM coleta.requisito WHERE visto_em >= ?""")
                    .param(inicio.toEpochMilli())
                    .query((rs, i) -> new Linha(rs.getString("vaga_id"), rs.getString("skill"), rs.getString("tipo"),
                            Segmento.de(rs.getString("segmento")), Instant.ofEpochMilli(rs.getLong("visto_em"))))
                    .list();
        } catch (DataAccessException e) {
            log.warn("Arquivo de requisitos indisponível (coleta.requisito): {}", e.getMostSpecificCause().getMessage());
            return new Tendencia(false, segmento, rotulos, rotulos.stream().map(r -> 0L).toList(), List.of(),
                    new EnumMap<>(Segmento.class));
        }

        // por segmento (sempre todos, para comparar), vagas distintas por skill
        Map<Segmento, Map<String, Set<String>>> seg = new EnumMap<>(Segmento.class);
        for (Linha l : linhas) {
            seg.computeIfAbsent(l.segmento(), k -> new HashMap<>())
                    .computeIfAbsent(l.skill(), k -> new HashSet<>()).add(l.vagaId());
        }
        Map<Segmento, List<SkillTotal>> porSegmento = new EnumMap<>(Segmento.class);
        seg.forEach((s, m) -> porSegmento.put(s, ordenar(m).limit(t)
                .map(e -> new SkillTotal(e.getKey(), e.getValue().size())).toList()));

        // série mensal do recorte pedido
        Map<String, Set<String>> total = new HashMap<>();
        Map<String, Set<String>> obrig = new HashMap<>();
        Map<String, Map<Integer, Set<String>>> mes = new HashMap<>();
        List<Set<String>> vagasMes = new ArrayList<>();
        rotulos.forEach(r -> vagasMes.add(new HashSet<>()));
        for (Linha l : linhas) {
            if (segmento != null && l.segmento() != segmento) {
                continue;
            }
            int i = (int) java.time.temporal.ChronoUnit.MONTHS.between(primeiro, YearMonth.from(l.vistoEm().atZone(ZONA)));
            if (i < 0 || i >= rotulos.size()) {
                continue;
            }
            total.computeIfAbsent(l.skill(), k -> new HashSet<>()).add(l.vagaId());
            if ("OBRIGATORIA".equals(l.tipo())) {
                obrig.computeIfAbsent(l.skill(), k -> new HashSet<>()).add(l.vagaId());
            }
            mes.computeIfAbsent(l.skill(), k -> new HashMap<>()).computeIfAbsent(i, k -> new HashSet<>())
                    .add(l.vagaId());
            vagasMes.get(i).add(l.vagaId());
        }
        List<SkillMes> skills = ordenar(total).limit(t).map(e -> {
            List<Long> serie = new ArrayList<>();
            Map<Integer, Set<String>> m = mes.getOrDefault(e.getKey(), Map.of());
            for (int i = 0; i < rotulos.size(); i++) {
                serie.add((long) m.getOrDefault(i, Set.of()).size());
            }
            return new SkillMes(e.getKey(), e.getValue().size(), obrig.getOrDefault(e.getKey(), Set.of()).size(),
                    serie);
        }).toList();
        return new Tendencia(true, segmento, rotulos, vagasMes.stream().map(s -> (long) s.size()).toList(), skills,
                new LinkedHashMap<>(porSegmento));
    }

    private static java.util.stream.Stream<Map.Entry<String, Set<String>>> ordenar(Map<String, Set<String>> m) {
        return m.entrySet().stream().sorted(Comparator.<Map.Entry<String, Set<String>>>comparingInt(
                e -> e.getValue().size()).reversed().thenComparing(Map.Entry::getKey));
    }
}
