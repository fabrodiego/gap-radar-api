package dev.fabrodiego.gapradar.api.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** O cliente fala com um servidor HTTP local no lugar da API do Claude; nada sai da máquina. */
class ClienteClaudeApiTest {

    private ServerSocket servidor;
    private volatile String pedido;
    private final Map<String, String> cabecalhos = new ConcurrentHashMap<>();

    @AfterEach
    void desligar() throws IOException {
        if (servidor != null) {
            servidor.close();
        }
    }

    /** ServerSocket puro: o HttpServer do JDK não abre no Windows de quem mantém este código. */
    private ClienteClaudeApi clienteQueRecebe(int status, String corpo) throws IOException {
        servidor = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        var atende = new Thread(() -> {
            try (var conexao = servidor.accept()) {
                var entrada = new BufferedInputStream(conexao.getInputStream());
                for (String linha = linha(entrada); !linha.isEmpty(); linha = linha(entrada)) {
                    int dois = linha.indexOf(':');
                    if (dois > 0) {
                        cabecalhos.put(linha.substring(0, dois).toLowerCase(Locale.ROOT),
                                linha.substring(dois + 1).strip());
                    }
                }
                int tamanho = Integer.parseInt(cabecalhos.get("content-length"));
                pedido = new String(entrada.readNBytes(tamanho), StandardCharsets.UTF_8);
                byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
                var saida = conexao.getOutputStream();
                saida.write(("HTTP/1.1 " + status + " X\r\nContent-Type: application/json\r\nContent-Length: "
                        + bytes.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                saida.write(bytes);
                saida.flush();
            } catch (IOException ignorada) {
                // o teste falha na chamada do cliente
            }
        });
        atende.setDaemon(true);
        atende.start();
        return new ClienteClaudeApi("chave-de-teste", "http://127.0.0.1:" + servidor.getLocalPort());
    }

    private static String linha(InputStream entrada) throws IOException {
        var linha = new StringBuilder();
        for (int c = entrada.read(); c != -1 && c != '\n'; c = entrada.read()) {
            if (c != '\r') {
                linha.append((char) c);
            }
        }
        return linha.toString();
    }

    private static String mensagem(String motivo, String... textos) {
        var blocos = new StringBuilder();
        for (String t : textos) {
            blocos.append(blocos.isEmpty() ? "" : ",").append("{\"type\":\"text\",\"text\":\"").append(t).append("\"}");
        }
        return "{\"id\":\"msg_teste\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-opus-5-5\","
                + "\"content\":[" + blocos + "],\"stop_reason\":\"" + motivo + "\",\"stop_sequence\":null,"
                + "\"usage\":{\"input_tokens\":1,\"output_tokens\":1}}";
    }

    @Test
    void semChaveFicaIndisponivelEExplicaOQueFalta() {
        var cliente = new ClienteClaudeApi(null, null);

        assertFalse(cliente.disponivel());
        var erro = assertThrows(IaException.class, () -> cliente.texto("sistema", "pergunta", 100));
        assertTrue(erro.getMessage().contains("ANTHROPIC_API_KEY"), erro.getMessage());
    }

    @Test
    void enviaAPerguntaEJuntaOsBlocosDeTexto() throws IOException {
        var cliente = clienteQueRecebe(200, mensagem("end_turn", "Olá, ", "mundo"));

        assertTrue(cliente.disponivel());
        assertEquals("Olá, mundo", cliente.texto("seja breve", "diga olá", 321));

        JsonNode json = JsonMapper.builder().build().readTree(pedido);
        assertEquals("claude-opus-5-5", json.path("model").asString());
        assertEquals(321, json.path("max_tokens").asInt());
        assertEquals("seja breve", json.path("system").asString());
        assertEquals("medium", json.path("output_config").path("effort").asString());
        assertTrue(json.path("messages").toString().contains("diga olá"), pedido);
        assertEquals("Bearer chave-de-teste", cabecalhos.get("authorization"));
        // recusa por filtro de segurança é refeita pela própria API em outro modelo
        assertEquals("default", json.path("fallbacks").asString());
        assertTrue(cabecalhos.get("anthropic-beta").contains("server-side-fallback-2026-07-01"));
    }

    @Test
    void recusaViraIaException() throws IOException {
        var cliente = clienteQueRecebe(200, mensagem("refusal"));

        var erro = assertThrows(IaException.class, () -> cliente.texto("s", "u", 100));
        assertTrue(erro.getMessage().contains("recusou"), erro.getMessage());
    }

    @Test
    void respostaCortadaViraIaException() throws IOException {
        var cliente = clienteQueRecebe(200, mensagem("max_tokens", "pela met"));

        var erro = assertThrows(IaException.class, () -> cliente.texto("s", "u", 100));
        assertTrue(erro.getMessage().contains("cortada"), erro.getMessage());
    }

    @Test
    void erroDaApiViraIaExceptionComOStatus() throws IOException {
        var cliente = clienteQueRecebe(400,
                "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"ruim\"}}");

        var erro = assertThrows(IaException.class, () -> cliente.texto("s", "u", 100));
        assertTrue(erro.getMessage().contains("400"), erro.getMessage());
    }
}
