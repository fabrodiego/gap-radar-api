package dev.gutubir.radar.candidatura;

import dev.gutubir.radar.candidatura.Candidatura.Status;
import dev.gutubir.radar.pessoa.Pessoa;
import dev.gutubir.radar.vaga.Segmento;
import dev.gutubir.radar.vaga.SegmentoClassifier;
import dev.gutubir.radar.vaga.Vaga;
import dev.gutubir.radar.vaga.VagaRepository;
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

/** Números do painel: vagas coletadas nos últimos N dias, match por pessoa, gaps de skills e candidaturas. */
@Service
public class DashboardService {

    static final int NOTA_MATCH = 60;
    static final int TOP_GAPS = 10;
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    public record SegmentoTotal(Segmento segmento, long total) {}

    public record Gap(String skill, long vagas) {}

    public record Contagem(long iniciadas, long concluidas) {}

    public record DiaTotal(String dia, long total) {}

    public record MatchTotais(long DIEGO, long RAFAEL, long AMBOS, long NENHUM) {}

    public record Dashboard(List<SegmentoTotal> vagasPorSegmento, MatchTotais match, Map<Pessoa, List<Gap>> topGaps,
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
        return montar(dias, Instant.now());
    }

    Dashboard montar(int dias, Instant agora) {
        int n = Math.max(1, Math.min(dias, 365));
        LocalDate hoje = agora.atZone(ZONA).toLocalDate();
        LocalDate primeiro = hoje.minusDays(n - 1L);
        List<Vaga> doPeriodo = vagas.coletadasEntre(primeiro.atStartOfDay(ZONA).toInstant(), agora.plusSeconds(1));

        Map<Segmento, Long> porSegmento = new EnumMap<>(Segmento.class);
        Map<LocalDate, Long> porDia = new HashMap<>();
        for (Vaga v : doPeriodo) {
            porSegmento.merge(SegmentoClassifier.classificar(v.titulo(), v.descricao()), 1L, Long::sum);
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
        for (Vaga v : doPeriodo) {
            boolean d = false, r = false;
            for (var det : match.detalhe(v, skills)) {
                boolean bate = det.nota() >= NOTA_MATCH;
                d |= bate && det.pessoa() == Pessoa.DIEGO;
                r |= bate && det.pessoa() == Pessoa.RAFAEL;
                det.faltam().forEach(s -> faltas.get(det.pessoa()).merge(s, 1L, Long::sum));
            }
            diego += d ? 1 : 0;
            rafael += r ? 1 : 0;
            ambos += d && r ? 1 : 0;
            nenhum += !d && !r ? 1 : 0;
        }
        Map<Pessoa, List<Gap>> topGaps = new LinkedHashMap<>();
        faltas.forEach((p, m) -> topGaps.put(p, m.entrySet().stream()
                .map(e -> new Gap(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(Gap::vagas).reversed().thenComparing(Gap::skill))
                .limit(TOP_GAPS).toList()));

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

        return new Dashboard(segmentos, new MatchTotais(diego, rafael, ambos, nenhum), topGaps,
                candidaturasPorPessoa, dia);
    }
}
