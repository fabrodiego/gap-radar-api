package dev.fabrodiego.gapradar.api.pessoa;

import dev.fabrodiego.gapradar.api.ia.ClienteClaude;
import dev.fabrodiego.gapradar.api.ia.IaException;
import dev.fabrodiego.gapradar.api.tech.DicionarioTech;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lê o texto do PDF de carreira (LinkedIn ou currículo) e devolve experiências e projetos, usando o Claude.
 * Sem IA ligada ou sem PDF guardado, devolve vazio. Tecnologia que a IA cita e o texto não tem é descartada.
 */
@Component
public class LeitorCarreira {

    private static final Logger log = LoggerFactory.getLogger(LeitorCarreira.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int MAX_TEXTO = 30_000;

    static final String SISTEMA = """
            Você lê o texto extraído do PDF de carreira de uma pessoa (perfil do LinkedIn ou currículo).
            Devolva só um JSON, sem comentário e sem bloco de código, neste formato:
            {"experiencias":[{"empresa":"","cargo":"","inicio":"","fim":"","descricao":"","tecnologias":[""]}],
             "projetos":[{"nome":"","descricao":"","tecnologias":[""]}]}
            Regras:
            - Use só o que está escrito no texto. Não invente empresa, cargo, data, projeto nem tecnologia.
            - inicio e fim como estão no texto (ex.: "mar 2024"); fim vazio quando for o emprego atual.
            - descricao curta, em português, com no máximo 2 frases.
            - Sem experiência ou sem projeto, devolva a lista vazia.
            """;

    public record Experiencia(String empresa, String cargo, String inicio, String fim, String descricao,
            List<String> tecnologias) {}

    public record Projeto(String nome, String descricao, List<String> tecnologias) {}

    public record Carreira(List<Experiencia> experiencias, List<Projeto> projetos) {}

    private final ClienteClaude claude;
    private final PessoaService pessoas;
    private final DicionarioTech dicionario;

    public LeitorCarreira(ClienteClaude claude, PessoaService pessoas, DicionarioTech dicionario) {
        this.claude = claude;
        this.pessoas = pessoas;
        this.dicionario = dicionario;
    }

    /** A carreira da pessoa, a partir do PDF do LinkedIn (ou do currículo, se não houver). */
    public Optional<Carreira> ler(Pessoa p) {
        if (!claude.disponivel()) {
            return Optional.empty();
        }
        Optional<String> texto = pessoas.texto(p, TipoTexto.LINKEDIN_PDF).filter(t -> !t.isBlank())
                .or(() -> pessoas.texto(p, TipoTexto.CURRICULO).filter(t -> !t.isBlank()));
        return texto.flatMap(this::ler);
    }

    Optional<Carreira> ler(String texto) {
        String fonte = texto.length() > MAX_TEXTO ? texto.substring(0, MAX_TEXTO) : texto;
        try {
            String resposta = claude.texto(SISTEMA, fonte, 4000);
            return Optional.of(interpretar(resposta, fonte));
        } catch (IaException e) {
            log.warn("Leitor de carreira: IA falhou: {}", e.getMessage());
            return Optional.empty();
        } catch (JacksonException | IllegalArgumentException e) {
            log.warn("Leitor de carreira: resposta da IA fora do formato: {}", e.getMessage());
            return Optional.empty();
        }
    }

    Carreira interpretar(String resposta, String fonte) {
        JsonNode raiz = JSON.readTree(semBlocoDeCodigo(resposta));
        if (!raiz.isObject()) {
            throw new IllegalArgumentException("esperava um objeto JSON");
        }
        Set<String> doTexto = dicionario.canonicas(fonte);
        String fonteMinuscula = fonte.toLowerCase(Locale.ROOT);
        List<Experiencia> experiencias = new ArrayList<>();
        for (JsonNode e : raiz.path("experiencias")) {
            String empresa = campo(e, "empresa");
            String cargo = campo(e, "cargo");
            if (empresa.isEmpty() && cargo.isEmpty()) {
                continue;
            }
            experiencias.add(new Experiencia(empresa, cargo, campo(e, "inicio"), campo(e, "fim"),
                    campo(e, "descricao"), tecnologias(e, doTexto, fonteMinuscula)));
        }
        List<Projeto> projetos = new ArrayList<>();
        for (JsonNode pr : raiz.path("projetos")) {
            String nome = campo(pr, "nome");
            if (nome.isEmpty()) {
                continue;
            }
            projetos.add(new Projeto(nome, campo(pr, "descricao"), tecnologias(pr, doTexto, fonteMinuscula)));
        }
        return new Carreira(List.copyOf(experiencias), List.copyOf(projetos));
    }

    /** Só fica a tecnologia que o próprio texto cita (regra de ouro: nada fora do perfil). */
    private List<String> tecnologias(JsonNode item, Set<String> doTexto, String fonteMinuscula) {
        List<String> ok = new ArrayList<>();
        for (JsonNode t : item.path("tecnologias")) {
            String nome = t.asString("").strip();
            if (nome.isEmpty()) {
                continue;
            }
            String canonica = dicionario.canonizar(nome);
            boolean citada = doTexto.contains(canonica)
                    || (!dicionario.conhece(canonica) && fonteMinuscula.contains(nome.toLowerCase(Locale.ROOT)));
            if (!citada) {
                log.info("Leitor de carreira: descartei a tecnologia '{}', que o texto não cita", nome);
            } else if (!ok.contains(canonica)) {
                ok.add(canonica);
            }
        }
        return List.copyOf(ok);
    }

    private static String campo(JsonNode no, String nome) {
        return no.path(nome).asString("").strip();
    }

    private static String semBlocoDeCodigo(String resposta) {
        String r = resposta.strip();
        int inicio = r.indexOf('{');
        int fim = r.lastIndexOf('}');
        if (inicio < 0 || fim < inicio) {
            throw new IllegalArgumentException("sem JSON na resposta");
        }
        return r.substring(inicio, fim + 1);
    }
}
