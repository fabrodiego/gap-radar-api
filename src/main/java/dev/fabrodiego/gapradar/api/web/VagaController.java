package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.candidatura.Candidatura;
import dev.fabrodiego.gapradar.api.candidatura.CandidaturaService;
import dev.fabrodiego.gapradar.api.candidatura.MatchService;
import dev.fabrodiego.gapradar.api.coletor.ColetorClient;
import dev.fabrodiego.gapradar.api.coletor.ColetorException;
import dev.fabrodiego.gapradar.api.perfil.Perfil;
import dev.fabrodiego.gapradar.api.vaga.Etapas;
import dev.fabrodiego.gapradar.api.perfil.PerfilService;
import dev.fabrodiego.gapradar.api.salario.EstimadorSalario;
import dev.fabrodiego.gapradar.api.salario.Salario;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import dev.fabrodiego.gapradar.api.vaga.Status;
import dev.fabrodiego.gapradar.api.vaga.Trilha;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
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
            java.time.Instant etapaDesde, List<String> estudando, String trilha,
            List<MatchService.Resumo> match, List<Candidatura> candidaturas) {}

    private final VagaRepository repo;
    private final MatchService matches;
    private final CandidaturaService candidaturas;
    private final ColetorClient coletor;
    private final EstimadorSalario salarios;
    private final PerfilService perfis;
    private final Etapas etapas;

    public VagaController(VagaRepository repo, ColetorClient coletor, EstimadorSalario salarios, PerfilService perfis,
            Etapas etapas, MatchService matches, CandidaturaService candidaturas) {
        this.matches = matches;
        this.candidaturas = candidaturas;
        this.etapas = etapas;
        this.salarios = salarios;
        this.perfis = perfis;
        this.repo = repo;
        this.coletor = coletor;
    }

    @GetMapping("/vagas")
    public List<VagaComSalario> listar(@RequestParam(required = false) Segmento segmento,
            @RequestParam(defaultValue = "false") boolean encerradas) {
        var sites = repo.outrosSites();
        var desde = repo.ultimaMudancaDeEtapa();
        Perfil perfil = perfilOuNull();
        var vagas = repo.listarFeed(segmento, encerradas);
        var skills = matches.skillsPorPessoa();
        var cands = candidaturas.todas();
        return vagas.stream().map(v -> ver(v, sites.get(v.id()), desde.get(v.id()), perfil, skills,
                cands.getOrDefault(v.id(), List.of()))).toList();
    }

    /** Quantas vagas abertas há em cada segmento. */
    @GetMapping("/vagas/segmentos")
    public Map<Segmento, Long> contagemPorSegmento() {
        return repo.contarPorSegmento();
    }

    private VagaComSalario ver(Vaga v) {
        return ver(v, repo.outrosSites().get(v.id()), repo.ultimaMudancaDeEtapa().get(v.id()), perfilOuNull(),
                matches.skillsPorPessoa(), candidaturas.listar(v.id()));
    }

    private VagaComSalario ver(Vaga v, List<VagaRepository.OutroSite> sites, java.time.Instant etapaDesde,
            Perfil perfil, java.util.Map<dev.fabrodiego.gapradar.api.pessoa.Pessoa, java.util.Set<String>> skills,
            List<Candidatura> cands) {
        return new VagaComSalario(v, salarios.estimar(v), sites == null ? List.of() : sites, etapaDesde,
                perfil == null ? List.of() : perfil.emEstudo(v.obrigatorias()), Trilha.de(v).chave(),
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
        return Map.of("versao", repo.versao(), "coletando", coletando());
    }

    @GetMapping("/vagas/{id}")
    public Map<String, Object> detalhe(@PathVariable String id) {
        Vaga v = repo.buscar(id).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("vaga", ver(v));
        out.put("etapas", repo.etapas(id));
        return out;
    }

    /** "Buscar agora": repassa para o collector. 202 com {execucaoId}; 409 se já houver uma coleta rodando. */
    @PostMapping({"/coletar", "/coleta"})
    public ResponseEntity<Map<String, Object>> coletar() {
        return ResponseEntity.accepted().body(coletor.coletar());
    }

    /**
     * A última execução do collector ({@code rodando} diz se ainda está coletando) e {@code proximaEm}, a próxima
     * coleta agendada em epoch milissegundos. Sem nenhuma execução ainda, vem só {@code rodando} e {@code proximaEm}.
     */
    @GetMapping({"/coletar/ultima", "/coleta/status"})
    public ResponseEntity<Map<String, Object>> ultimaColeta() {
        try {
            return ResponseEntity.ok(coletor.ultimaExecucao());
        } catch (ColetorException e) {
            if (e.status() == 404) {
                return ResponseEntity.noContent().build();
            }
            throw e;
        }
    }

    /** "Colar vaga": o collector lê, classifica e grava; aqui devolve a vaga criada. */
    @PostMapping("/vagas/importar")
    public VagaComSalario importar(@RequestBody ImportarPedido pedido) {
        Object id = coletor.importar(pedido.texto(), pedido.url()).get("id");
        return ver(repo.buscar(String.valueOf(id)).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada")));
    }

    @PatchMapping("/vagas/{id}")
    public VagaComSalario mudarStatus(@PathVariable String id, @RequestBody StatusPedido pedido) {
        return ver(etapas.mudar(id, pedido.status()));
    }

    private boolean coletando() {
        try {
            return Boolean.TRUE.equals(coletor.ultimaExecucao().get("rodando"));
        } catch (RuntimeException e) {
            return false;
        }
    }
}
