package dev.fabrodiego.gapradar.api.ia;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaTextBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import dev.fabrodiego.gapradar.api.Segredos;
import java.nio.file.Path;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Claude via SDK oficial. A chave vem de ANTHROPIC_API_KEY ou do arquivo .env na pasta do projeto
 * (linha ANTHROPIC_API_KEY=...). O .env está no .gitignore.
 */
@Component
public class ClienteClaudeApi implements ClienteClaude {

    static final String MODELO = "claude-opus-5-5";

    private final AnthropicClient client;

    @Autowired
    public ClienteClaudeApi(@Value("${radar.home}") String home) {
        this(Segredos.ler(Path.of(home, ".env"), "ANTHROPIC_API_KEY"), null);
    }

    /** {@code urlBase} nula usa o endereço oficial; os testes apontam para um servidor local. */
    ClienteClaudeApi(String chave, String urlBase) {
        if (chave == null) {
            this.client = null;
            return;
        }
        var builder = AnthropicOkHttpClient.builder().apiKey(chave);
        if (urlBase != null) {
            builder.baseUrl(urlBase);
        }
        this.client = builder.build();
    }

    @Override
    public boolean disponivel() {
        return client != null;
    }

    @Override
    public String texto(String sistema, String usuario, int maxTokens) {
        if (client == null) {
            throw new IaException("IA desligada: configure ANTHROPIC_API_KEY");
        }
        MessageCreateParams params = MessageCreateParams.builder()
                .model(MODELO)
                .maxTokens(maxTokens)
                .system(sistema)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
                // se um filtro de segurança recusar, a própria API refaz o pedido em outro modelo
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .addUserMessage(usuario)
                .build();
        BetaMessage resposta;
        try {
            resposta = client.beta().messages().create(params);
        } catch (AnthropicServiceException e) {
            throw new IaException("A API do Claude respondeu erro " + e.statusCode() + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IaException("Falha ao chamar o Claude: " + e.getMessage(), e);
        }
        String motivo = resposta.stopReason().map(Object::toString).orElse("");
        if (motivo.equalsIgnoreCase("refusal")) {
            throw new IaException("O Claude recusou este pedido; o texto ficou sem IA.");
        }
        if (motivo.equalsIgnoreCase("max_tokens")) {
            throw new IaException("A resposta da IA foi cortada (limite de tamanho).");
        }
        return resposta.content().stream().flatMap(b -> b.text().stream()).map(BetaTextBlock::text)
                .collect(Collectors.joining());
    }
}
