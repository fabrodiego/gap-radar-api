package dev.fabrodiego.gapradar.api.pessoa;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** API pública do GitHub, sem token (só lê repositórios públicos). */
@Component
public class GithubApi implements GithubRepos {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private HttpClient http;

    private synchronized HttpClient http() {
        if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        }
        return http;
    }

    @Override
    public Resumo buscar(String usuario) throws IOException, InterruptedException {
        var req = HttpRequest.newBuilder(URI.create("https://api.github.com/users/" + usuario + "/repos?per_page=100"))
                .timeout(Duration.ofSeconds(30)).header("Accept", "application/vnd.github+json")
                .header("User-Agent", "gap-radar-api/0.1 (uso pessoal)").GET().build();
        HttpResponse<String> resp = http().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() != 200) {
            throw new IOException("GitHub respondeu HTTP " + resp.statusCode());
        }
        return ler(resp.body());
    }

    static Resumo ler(String json) {
        Set<String> linguagens = new LinkedHashSet<>();
        Set<String> topics = new LinkedHashSet<>();
        for (JsonNode repo : JSON.readTree(json)) {
            String lang = repo.path("language").asString(null);
            if (lang != null) {
                linguagens.add(lang);
            }
            repo.path("topics").forEach(t -> topics.add(t.asString()));
        }
        return new Resumo(java.util.List.copyOf(linguagens), java.util.List.copyOf(topics));
    }
}
