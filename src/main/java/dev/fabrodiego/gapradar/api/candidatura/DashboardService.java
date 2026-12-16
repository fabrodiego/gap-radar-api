package dev.fabrodiego.gapradar.api.candidatura;

import dev.fabrodiego.gapradar.api.candidatura.Candidatura.Status;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Números do painel: vagas coletadas nos últimos N dias, match por pessoa, gaps de skills e candidaturas.
 * Com {@code segmento}, tudo é recortado nele; {@code gapsPorSegmento} sempre traz os gaps de cada segmento.
 */
@Service
public class DashboardService {

    static final int NOTA_MATCH = 60;
    static final int TOP_GAPS = 10;
    static final int TOP_GAPS_SEGMENTO = 5;
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    public record SegmentoTotal(Segmento segmento, long total) {}

    public record Gap(String skill, long vagas) {}

    public record Contagem(long iniciadas, long concluidas) {}

    public record DiaTotal(String dia, long total) {}

    public record MatchTotais(long DIEGO, long RAFAEL, long AMBOS, long NENHUM) {}

    public record Dashboard(Segmento segmento, List<SegmentoTotal> vagasPorSegmento, MatchTotais match,
            Map<Pessoa, List<Gap>> topGaps, Map<Segmento, Map<Pessoa, List<Gap>>> gapsPorSegmento,
            Map<Pessoa, Contagem> candidaturas, List<DiaTotal> novasPorDia) {}

    private final VagaRepository vagas;
    private final MatchService match;
    private final CandidaturaService candidaturas;

    public DashboardService(VagaRepository vagas, MatchService match, CandidaturaService candidaturas) {
        this.vagas = vagas;
        this.match = match;
        this.candidaturas = candidaturas;
    }

    public Dashboard montar(int dias) {
        return montar(dias, null);
    }

    public Dashboard montar(int dias, Segmento segmento) {
        return montar(dias, segmento, Instant.now());
    }

    Dashboard montar(int dias, Segmento segmento, Instant agora) {
        int n = Math.max(1, Math.min(dias, 365));
        LocalDate hoje = agora.atZone(ZONA).toLocalDate();
        LocalDate primeiro = hoje.minusDays(n - 1L);
        List<Vaga> todasDoPeriodo = vagas.coletadasEntre(primeiro.atStartOfDay(ZONA).toInstant(),
                agora.plusSeconds(1));
        List<Vaga> doPeriodo = segmento == null ? todasDoPeriodo
                : todasDoPeriodo.stream().filter(v -> v.segmento() == segmento).toList();

        Map<Segmento, Long> porSegmento = new EnumMap<>(Segmento.class);
        Map<LocalDate, Long> porDia = new HashMap<>();
        for (Vaga v : doPeriodo) {
            porSegmento.merge(v.segmento(), 1L, Long::sum);
            porDia.merge(v.coletadaEm().atZone(ZONA).toLocalDate(), 1L, Long::sum);
        }
        List<SegmentoTotal> segmentos = porSegmento.entrySet().stream()
                .map(e -> new SegmentoTotal(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(SegmentoTotal::total).reversed()).toList();
        List<DiaTotal> dia = new ArrayList<>();
        for (LocalDate d = primeiro; !d.isAfter(hoje); d = d.plusDays(1)) {
            dia.add(new DiaTotal(d.toString(), porDia.getOrDefault(d, 0L)));
        }

        var skills = match.skillsPorPessoa();
        long diego = 0, rafael = 0, ambos = 0, nenhum = 0;
        Map<Pessoa, Map<String, Long>> faltas = new EnumMap<>(Pessoa.class);
        for (Pessoa p : Pessoa.values()) {
            faltas.put(p, new HashMap<>());
        }
        Map<Segmento, Map<Pessoa, Map<String, Long>>> faltasSeg = new EnumMap<>(Segmento.class);
        for (Vaga v : todasDoPeriodo) {
            boolean conta = segmento == null || v.segmento() == segmento;
            boolean d = false, r = false;
            for (var det : match.detalhe(v, skills)) {
                var porSeg = faltasSeg.computeIfAbsent(v.segmento(), k -> new EnumMap<>(Pessoa.class))
                        .computeIfAbsent(det.pessoa(), k -> new HashMap<>());
                det.faltam().forEach(s -> porSeg.merge(s, 1L, Long::sum));
                if (!conta) {
                    continue;
                }
                boolean bate = det.nota() >= NOTA_MATCH;
                d |= bate && det.pessoa() == Pessoa.DIEGO;
                r |= bate && det.pessoa() == Pessoa.RAFAEL;
                det.faltam().forEach(s -> faltas.get(det.pessoa()).merge(s, 1L, Long::sum));
            }
            if (!conta) {
                continue;
            }
            diego += d ? 1 : 0;
            rafael += r ? 1 : 0;
            ambos += d && r ? 1 : 0;
            nenhum += !d && !r ? 1 : 0;
        }
        Map<Pessoa, List<Gap>> topGaps = new LinkedHashMap<>();
        faltas.forEach((p, m) -> topGaps.put(p, top(m, TOP_GAPS)));
        Map<Segmento, Map<Pessoa, List<Gap>>> gapsPorSegmento = new EnumMap<>(Segmento.class);
        faltasSeg.forEach((sg, porPessoa) -> {
            Map<Pessoa, List<Gap>> m = new EnumMap<>(Pessoa.class);
            porPessoa.forEach((p, f) -> m.put(p, top(f, TOP_GAPS_SEGMENTO)));
            gapsPorSegmento.put(sg, m);
        });

        Set<String> ids = doPeriodo.stream().map(Vaga::id).collect(Collectors.toSet());
        Map<Pessoa, long[]> cont = new EnumMap<>(Pessoa.class);
        for (Pessoa p : Pessoa.values()) {
            cont.put(p, new long[2]);
        }
        candidaturas.todas().forEach((id, lista) -> {
            if (ids.contains(id)) {
                for (Candidatura c : lista) {
                    cont.get(c.pessoa())[0]++;
                    cont.get(c.pessoa())[1] += c.status() == Status.CONCLUIDA ? 1 : 0;
                }
            }
        });
        Map<Pessoa, Contagem> candidaturasPorPessoa = new LinkedHashMap<>();
        cont.forEach((p, c) -> candidaturasPorPessoa.put(p, new Contagem(c[0], c[1])));

        return new Dashboard(segmento, segmentos, new MatchTotais(diego, rafael, ambos, nenhum), topGaps,
                gapsPorSegmento, candidaturasPorPessoa, dia);
    }

    private static List<Gap> top(Map<String, Long> faltas, int limite) {
        return faltas.entrySet().stream()
                .map(e -> new Gap(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(Gap::vagas).reversed().thenComparing(Gap::skill))
                .limit(limite).toList();
    }
}
