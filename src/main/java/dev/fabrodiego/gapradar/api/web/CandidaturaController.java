package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.candidatura.Candidatura;
import dev.fabrodiego.gapradar.api.candidatura.CandidaturaService;
import dev.fabrodiego.gapradar.api.candidatura.MatchService;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Match da vaga com cada perfil e as candidaturas (com o PDF ATS). */
@RestController
@RequestMapping("/api/vagas/{id}")
public class CandidaturaController {

    private final VagaRepository vagas;
    private final MatchService match;
    private final CandidaturaService candidaturas;

    public CandidaturaController(VagaRepository vagas, MatchService match, CandidaturaService candidaturas) {
        this.vagas = vagas;
        this.match = match;
        this.candidaturas = candidaturas;
    }

    @GetMapping("/match")
    public List<MatchService.Detalhe> match(@PathVariable String id) {
        return match.detalhe(vagas.buscar(id).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada")));
    }

    @GetMapping("/candidaturas")
    public List<Candidatura> listar(@PathVariable String id) {
        return candidaturas.listar(id);
    }

    @PostMapping("/candidaturas/{pessoa}/iniciar")
    public Candidatura iniciar(@PathVariable String id, @PathVariable String pessoa) {
        return candidaturas.iniciar(id, Pessoa.de(pessoa));
    }

    @PostMapping("/candidaturas/{pessoa}/concluir")
    public Candidatura concluir(@PathVariable String id, @PathVariable String pessoa) {
        return candidaturas.concluir(id, Pessoa.de(pessoa));
    }

    @GetMapping("/candidaturas/{pessoa}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String id, @PathVariable String pessoa) {
        Pessoa p = Pessoa.de(pessoa);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "inline; filename=\"curriculo-" + p.name().toLowerCase() + ".pdf\"")
                .body(candidaturas.pdf(id, p));
    }
}
