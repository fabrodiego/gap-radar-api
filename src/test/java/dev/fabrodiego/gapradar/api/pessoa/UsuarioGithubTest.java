package dev.fabrodiego.gapradar.api.pessoa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class UsuarioGithubTest {

    @Test
    void aceitaUsuarioArrobaELink() {
        assertEquals("octocat", PessoaService.usuarioDoGithub("octocat"));
        assertEquals("octocat", PessoaService.usuarioDoGithub(" @octocat "));
        assertEquals("octocat", PessoaService.usuarioDoGithub("https://github.com/octocat"));
        assertEquals("octocat", PessoaService.usuarioDoGithub("https://www.github.com/octocat/"));
        assertEquals("octocat", PessoaService.usuarioDoGithub("github.com/octocat?tab=repositories"));
        assertEquals("octocat", PessoaService.usuarioDoGithub("HTTPS://GitHub.com/octocat/repo"));
    }

    @Test
    void vazioViraNulo() {
        assertNull(PessoaService.usuarioDoGithub(null));
        assertNull(PessoaService.usuarioDoGithub("https://github.com/"));
    }
}
