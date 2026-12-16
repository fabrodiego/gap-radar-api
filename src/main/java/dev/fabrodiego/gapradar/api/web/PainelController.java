package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.perfil.PerfilService;
import dev.fabrodiego.gapradar.api.relatorio.Relatorio;
import dev.fabrodiego.gapradar.api.relatorio.RelatorioSemanal;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import dev.fabrodiego.gapradar.api.vaga.Trilha;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Perfil, relatório e links de busca para os sites que não deixam coletar. */
@RestController
@RequestMapping("/api")
public class PainelController {

    /** {@code trilha} é "dev" ou "devops": a tela mostra os links da trilha que está aberta. */
    public record LinkBusca(String site, String rotulo, String url, String trilha) {
        public LinkBusca(String site, String rotulo, String url) {
            this(site, rotulo, url, "dev");
        }
    }

    private final PerfilService perfis;
    private final VagaRepository repo;

    public PainelController(PerfilService perfis, VagaRepository repo) {
        this.perfis = perfis;
        this.repo = repo;
    }

    @GetMapping("/perfil")
    public Map<String, Object> perfil() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("arquivo", perfis.arquivo().toAbsolutePath().normalize().toString());
        // a busca no Google (JSearch) agora é do collector
        out.put("googleConfigurado", true);
        out.put("tecnologiasDesconhecidas", perfis.nomesDesconhecidos());
        out.put("perfil", perfis.atual());
        return out;
    }

    @PostMapping("/perfil/reclassificar")
    public Map<String, Integer> reclassificar() {
        // faixa e faltando são calculados na leitura: editar o perfil já vale, não há o que regravar
        return Map.of("vagas", repo.listar().size());
    }

    @GetMapping("/relatorio")
    public Relatorio relatorio(@RequestParam(required = false) LocalDate semana,
            @RequestParam(required = false, defaultValue = "dev") String trilha,
            @RequestParam(required = false) Segmento segmento) {
        LocalDate dia = semana == null ? LocalDate.now(ZoneId.of("America/Sao_Paulo")) : semana;
        if (segmento != null) {
            // o segmento já separa as áreas: a trilha não recorta de novo
            return RelatorioSemanal.gerar(RelatorioSemanal.segundaDe(dia), repo.listar(), perfis.atual(), segmento);
        }
        Trilha t = "devops".equalsIgnoreCase(trilha) ? Trilha.DEVOPS : Trilha.DEV;
        return RelatorioSemanal.gerar(RelatorioSemanal.segundaDe(dia), repo.listar(), perfis.atual(), t);
    }

    @GetMapping("/links-busca")
    public List<LinkBusca> links() {
        return List.of(
                new LinkBusca("linkedin", "LinkedIn · Remoto · últimas 24h",
                        "https://www.linkedin.com/jobs/search/?keywords=desenvolvedor%20j%C3%BAnior&location=Brasil"
                                + "&f_WT=2&f_E=1%2C2&f_TPR=r86400"),
                new LinkBusca("linkedin", "LinkedIn · Grande Florianópolis · presencial/híbrido · 24h",
                        "https://www.linkedin.com/jobs/search/?keywords=desenvolvedor%20j%C3%BAnior"
                                + "&location=Florian%C3%B3polis%2C%20Santa%20Catarina%2C%20Brasil&distance=25"
                                + "&f_WT=1%2C3&f_E=1%2C2&f_TPR=r86400"),
                new LinkBusca("indeed", "Indeed · Grande Florianópolis · último dia",
                        "https://br.indeed.com/jobs?q=desenvolvedor+j%C3%BAnior&l=Florian%C3%B3polis%2C+SC"
                                + "&radius=25&fromage=1"),
                new LinkBusca("indeed", "Indeed · Remoto · último dia",
                        "https://br.indeed.com/jobs?q=desenvolvedor+j%C3%BAnior+remoto&l=Brasil&fromage=1"),
                new LinkBusca("gupy", "Gupy · busca no site",
                        "https://portal.gupy.io/job-search/term=desenvolvedor%20j%C3%BAnior"),
                new LinkBusca("linkedin", "LinkedIn · DevOps · Remoto · 7 dias",
                        "https://www.linkedin.com/jobs/search/?keywords=devops%20j%C3%BAnior&location=Brasil"
                                + "&f_WT=2&f_E=1%2C2&f_TPR=r604800", "devops"),
                new LinkBusca("linkedin", "LinkedIn · Infraestrutura e cloud · Grande Florianópolis · 7 dias",
                        "https://www.linkedin.com/jobs/search/?keywords=infraestrutura%20cloud%20j%C3%BAnior"
                                + "&location=Florian%C3%B3polis%2C%20Santa%20Catarina%2C%20Brasil&distance=25"
                                + "&f_E=1%2C2&f_TPR=r604800", "devops"),
                new LinkBusca("indeed", "Indeed · DevOps · Brasil · 7 dias",
                        "https://br.indeed.com/jobs?q=devops+j%C3%BAnior&l=Brasil&fromage=7", "devops"),
                new LinkBusca("indeed", "Indeed · Infraestrutura · Grande Florianópolis · 7 dias",
                        "https://br.indeed.com/jobs?q=infraestrutura+j%C3%BAnior&l=Florian%C3%B3polis%2C+SC"
                                + "&radius=25&fromage=7", "devops"),
                new LinkBusca("gupy", "Gupy · DevOps · busca no site",
                        "https://portal.gupy.io/job-search/term=devops%20j%C3%BAnior", "devops"));
    }
}
