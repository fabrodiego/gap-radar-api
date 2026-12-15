package dev.fabrodiego.gapradar.api.pessoa;

import java.io.IOException;
import java.util.List;

/** Acesso aos repositórios públicos de um usuário do GitHub. Interface para o teste não usar a rede. */
public interface GithubRepos {

    /** Linguagens e topics dos repositórios públicos. */
    record Resumo(List<String> linguagens, List<String> topics) {}

    Resumo buscar(String usuario) throws IOException, InterruptedException;
}
