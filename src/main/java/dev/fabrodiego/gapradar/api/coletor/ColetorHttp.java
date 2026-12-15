package dev.fabrodiego.gapradar.api.coletor;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Fala com o collector pela rede interna (COLLECTOR_URL e COLLECTOR_TOKEN, do ambiente). */
@Component
public class ColetorHttp implements ColetorClient {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {};

    private final String base;
    private final String token;
    private HttpClient http;

    public ColetorHttp(@Value("${radar.collector.url}") String base, @Value("${radar.collector.token:}") String token) {
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.token = token;
    }

    private synchronized HttpClient http() {
        if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        }
        return http;
    }

    @Override
    public Map<String, Object> coletar() {
        return enviar("POST", "/internal/coletar", null);
    }

    @Override
    public Map<String, Object> ultimaExecucao() {
        return enviar("GET", "/internal/execucoes/ultima", null);
    }

    @Override
    public Map<String, Object> importar(String texto, String url) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        if (texto != null) {
            corpo.put("texto", texto);
        }
        if (url != null) {
            corpo.put("url", url);
        }
        return enviar("POST", "/internal/importar", JSON.writeValueAsString(corpo));
    }

    private Map<String, Object> enviar(String metodo, String caminho, String json) {
        var req = HttpRequest.newBuilder(URI.create(base + caminho)).timeout(Duration.ofSeconds(60))
                .header("X-Collector-Token", token).header("Accept", "application/json");
        if (json == null) {
            req.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            req.header("Content-Type", "application/json").method(metodo, HttpRequest.BodyPublishers.ofString(json));
        }
        try {
            HttpResponse<String> r = http().send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() >= 400) {
                throw new ColetorException(r.statusCode(), mensagem(r.statusCode(), r.body()));
            }
            return r.body() == null || r.body().isBlank() ? Map.of() : JSON.readValue(r.body(), MAPA);
        } catch (IOException e) {
            throw new ColetorException(502, "Collector fora do ar");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ColetorException(502, "Collector interrompido");
        }
    }

    private static String mensagem(int status, String corpo) {
        try {
            Object erro = JSON.readValue(corpo, MAPA).get("erro");
            if (erro != null) {
                return erro.toString();
            }
        } catch (RuntimeException ignorada) {
            // corpo que não é JSON: usa a mensagem padrão
        }
        return status == 409 ? "Já há uma coleta rodando" : "Collector respondeu HTTP " + status;
    }
}
