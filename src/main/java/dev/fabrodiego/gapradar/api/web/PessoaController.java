package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService.PerfilPessoa;
import dev.fabrodiego.gapradar.api.pessoa.TipoTexto;
import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Os perfis fixos DIEGO e RAFAEL: links, currículo e skills com a origem de cada uma. */
@RestController
@RequestMapping("/api/perfis")
public class PessoaController {

    public record LinksPedido(String linkedin, String github) {}

    private final PessoaService service;

    public PessoaController(PessoaService service) {
        this.service = service;
    }

    @GetMapping
    public List<PerfilPessoa> listar() {
        return service.listar();
    }

    @GetMapping("/{pessoa}")
    public PerfilPessoa obter(@PathVariable String pessoa) {
        return service.obter(Pessoa.de(pessoa));
    }

    /** {@code tipo} é CURRICULO (padrão) ou LINKEDIN_PDF (o profile.pdf baixado do LinkedIn). */
    @PostMapping("/{pessoa}/curriculo")
    public PerfilPessoa curriculo(@PathVariable String pessoa, @RequestParam("arquivo") MultipartFile arquivo,
            @RequestParam(defaultValue = "CURRICULO") String tipo) throws IOException {
        TipoTexto t;
        try {
            t = TipoTexto.valueOf(tipo.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Tipo inválido: use CURRICULO ou LINKEDIN_PDF");
        }
        return service.gravarPdf(Pessoa.de(pessoa), t, arquivo.getInputStream());
    }

    @PutMapping("/{pessoa}")
    public PerfilPessoa atualizar(@PathVariable String pessoa, @RequestBody LinksPedido pedido) {
        return service.atualizar(Pessoa.de(pessoa), pedido.linkedin(), pedido.github());
    }
}
