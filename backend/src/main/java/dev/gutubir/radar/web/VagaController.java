package dev.gutubir.radar.web;

import dev.gutubir.radar.candidatura.Candidatura;
import dev.gutubir.radar.candidatura.CandidaturaService;
import dev.gutubir.radar.candidatura.MatchService;
import dev.gutubir.radar.coleta.ColetaService;
import dev.gutubir.radar.coleta.ImportadorManual;
import dev.gutubir.radar.coleta.ResultadoColeta;
import dev.gutubir.radar.coleta.VagasEncerradas;
import dev.gutubir.radar.perfil.Perfil;
import dev.gutubir.radar.vaga.Etapas;
import dev.gutubir.radar.perfil.PerfilService;
import dev.gutubir.radar.salario.EstimadorSalario;
import dev.gutubir.radar.salario.Salario;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.gutubir.radar.vaga.Segmento;
import dev.gutubir.radar.vaga.SegmentoClassifier;
import dev.gutubir.radar.vaga.Status;
import dev.gutubir.radar.vaga.Trilha;
import dev.gutubir.radar.vaga.Vaga;
import dev.gutubir.radar.vaga.VagaRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class VagaController {

    public record ImportarPedido(String url, String texto) {}

    public record StatusPedido(Status status) {}

    /** A vaga com a faixa salarial (informada ou estimada), calculada na hora: muda junto com as regras. */
    public record VagaComSalario(@JsonUnwrapped Vaga vaga, Salario salario, List<VagaRepository.OutroSite> tambemEm,
            java.time.Instant etapaDesde, List<String> estudando, String trilha, Segmento segmento,
            List<MatchService.Resumo> match, List<Candidatura> candidaturas) {}

    private final VagaRepository repo;
    private final MatchService matches;
    private final CandidaturaService candidaturas;
    private final ColetaService coleta;
    private final ImportadorManual importador;
    private final EstimadorSalario salarios;
    private final PerfilService perfis;
    private final Etapas etapas;
    private final VagasEncerradas encerradas;

    public VagaController(VagaRepository repo, ColetaService coleta, ImportadorManual importador,
            EstimadorSalario salarios, PerfilService perfis, Etapas etapas, VagasEncerradas encerradas,
            MatchService matches, CandidaturaService candidaturas) {
        this.matches = matches;
        this.candidaturas = candidaturas;
        this.etapas = etapas;
        this.encerradas = encerradas;
        this.salarios = salarios;
        this.perfis = perfis;
        this.repo = repo;
        this.coleta = coleta;
        this.importador = importador;
    }

    @GetMapping("/vagas")
    public List<VagaComSalario> listar(@RequestParam(required = false) Segmento segmento) {
        var sites = repo.outrosSites();
        var desde = repo.ultimaMudancaDeEtapa();
        Perfil perfil = perfilOuNull();
        var vagas = segmento == null ? repo.listar() : repo.listar(segmento);
        var skills = matches.skillsPorPessoa();
        var cands = candidaturas.todas();
        return vagas.stream().map(v -> ver(v, sites.get(v.id()), desde.get(v.id()), perfil, skills,
                cands.getOrDefault(v.id(), List.of()))).toList();
    }

    /** Quantas vagas há em cada segmento. */
    @GetMapping("/vagas/segmentos")
    public Map<Segmento, Long> contagemPorSegmento() {
        return repo.contarPorSegmento();
    }

    private VagaComSalario ver(Vaga v) {
        return ver(v, repo.outrosSites().get(v.id()), repo.ultimaMudancaDeEtapa().get(v.id()), perfilOuNull(),
                matches.skillsPorPessoa(), candidaturas.listar(v.id()));
    }

    private VagaComSalario ver(Vaga v, List<VagaRepository.OutroSite> sites, java.time.Instant etapaDesde,
            Perfil perfil, java.util.Map<dev.gutubir.radar.pessoa.Pessoa, java.util.Set<String>> skills,
            List<Candidatura> cands) {
        return new VagaComSalario(v, salarios.estimar(v), sites == null ? List.of() : sites, etapaDesde,
                perfil == null ? List.of() : perfil.emEstudo(v.obrigatorias()), Trilha.de(v).chave(),
                SegmentoClassifier.classificar(v.titulo(), v.descricao()),
                matches.detalhe(v, skills).stream().map(d -> new MatchService.Resumo(d.pessoa(), d.nota())).toList(),
                cands);
    }

    private Perfil perfilOuNull() {
        try {
            return perfis.atual();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A tela pergunta isto a cada meio minuto e recarrega a lista quando muda. */
    @GetMapping("/versao")
    public Map<String, Object> versao() {
        return Map.of("versao", repo.versao(), "coletando", coleta.emAndamento());
    }

    @GetMapping("/vagas/{id}")
    public Map<String, Object> detalhe(@PathVariable String id) {
        Vaga v = repo.buscar(id).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("vaga", ver(v));
        out.put("etapas", repo.etapas(id));
        return out;
    }

    @PostMapping("/coletar")
    public ResultadoColeta coletar() {
        return coleta.coletar();
    }

    @GetMapping("/coletar/ultima")
    public ResponseEntity<ResultadoColeta> ultimaColeta() {
        ResultadoColeta r = coleta.ultima();
        return r == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(r);
    }

    /** Vaga colada pelo Rafael: não passa pelo filtro (ele escolheu), mas é classificada. */
    @PostMapping("/vagas/importar")
    public VagaComSalario importar(@RequestBody ImportarPedido pedido) {
        return ver(coleta.importar(importador.importar(pedido.url(), pedido.texto())));
    }

    @PatchMapping("/vagas/{id}")
    public VagaComSalario mudarStatus(@PathVariable String id, @RequestBody StatusPedido pedido) {
        return ver(etapas.mudar(id, pedido.status()));
    }

    /** Confere agora quais vagas saíram do ar (o Radar também faz isso sozinho depois de cada coleta). */
    @PostMapping("/vagas/conferir-encerradas")
    public Map<String, Integer> conferirEncerradas() {
        return Map.of("encerradas", encerradas.conferir());
    }
}
