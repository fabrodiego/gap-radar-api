package dev.fabrodiego.gapradar.api.pessoa;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Os perfis fixos (DIEGO e RAFAEL) guardados no banco: links, texto do currículo e skills. */
@Service
public class PessoaService {

    private static final Logger log = LoggerFactory.getLogger(PessoaService.class);
    private static final Pattern LINKEDIN = Pattern.compile("^https://([a-z]{2,3}\\.)?linkedin\\.com/.+",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern GITHUB = Pattern.compile("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})$");

    /** Uma skill e o tipo de texto de onde ela saiu (a mesma skill aparece uma vez por origem). */
    public record Skill(String nome, TipoTexto origem) {}

    public record PerfilPessoa(Pessoa pessoa, String nome, String linkedin, String github, List<Skill> skills,
            Instant atualizadoEm, Instant curriculoEm, Instant linkedinPdfEm) {}

    private final JdbcClient jdbc;
    private final GithubRepos github;

    public PessoaService(DataSource dataSource, GithubRepos github) {
        this.jdbc = JdbcClient.create(dataSource);
        this.github = github;
    }

    public List<PerfilPessoa> listar() {
        List<PerfilPessoa> out = new ArrayList<>();
        for (Pessoa p : Pessoa.values()) {
            out.add(obter(p));
        }
        return out;
    }

    public PerfilPessoa obter(Pessoa p) {
        var linha = jdbc.sql("SELECT nome, linkedin_url, github_usuario, atualizado_em FROM app.pessoa_perfil WHERE pessoa=?")
                .param(p.name()).query((rs, i) -> {
                    long em = rs.getLong("atualizado_em");
                    boolean semData = rs.wasNull();
                    return new Object[] {rs.getString("nome"), rs.getString("linkedin_url"),
                        rs.getString("github_usuario"), semData ? null : Instant.ofEpochMilli(em)};
                }).optional().orElseThrow(() -> new java.util.NoSuchElementException("Perfil não encontrado"));
        Map<TipoTexto, String> textos = new EnumMap<>(TipoTexto.class);
        Map<TipoTexto, Instant> datas = new EnumMap<>(TipoTexto.class);
        jdbc.sql("SELECT tipo, texto, atualizado_em FROM app.pessoa_texto WHERE pessoa=?").param(p.name())
                .query((rs, i) -> {
                    var tipo = TipoTexto.valueOf(rs.getString("tipo"));
                    textos.put(tipo, rs.getString("texto"));
                    datas.put(tipo, Instant.ofEpochMilli(rs.getLong("atualizado_em")));
                    return 0;
                }).list();
        List<Skill> skills = new ArrayList<>();
        textos.forEach((tipo, texto) -> SkillsDictionary.extrair(texto).forEach(s -> skills.add(new Skill(s, tipo))));
        skills.sort(java.util.Comparator.comparing(Skill::nome).thenComparing(Skill::origem));
        return new PerfilPessoa(p, (String) linha[0], (String) linha[1], (String) linha[2], skills,
                (Instant) linha[3], datas.get(TipoTexto.CURRICULO), datas.get(TipoTexto.LINKEDIN_PDF));
    }

    /** O texto guardado de um tipo (currículo, PDF do LinkedIn ou GitHub), se houver. */
    public java.util.Optional<String> texto(Pessoa p, TipoTexto tipo) {
        return jdbc.sql("SELECT texto FROM app.pessoa_texto WHERE pessoa=? AND tipo=?").params(p.name(), tipo.name())
                .query(String.class).optional();
    }

    /** Extrai o texto do PDF (currículo ou profile.pdf do LinkedIn) e grava, trocando o do mesmo tipo. */
    public PerfilPessoa gravarPdf(Pessoa p, TipoTexto tipo, InputStream pdf) {
        if (tipo == TipoTexto.GITHUB) {
            throw new IllegalArgumentException("O tipo GITHUB vem do usuário do GitHub, não de PDF");
        }
        String texto;
        try (var doc = Loader.loadPDF(pdf.readAllBytes())) {
            texto = new PDFTextStripper().getText(doc).strip();
        } catch (IOException e) {
            throw new IllegalArgumentException("Não consegui ler o PDF: " + e.getMessage());
        }
        if (texto.isBlank()) {
            throw new IllegalArgumentException("O PDF não tem texto (é só imagem?)");
        }
        gravarTexto(p, tipo, texto);
        return obter(p);
    }

    /** Atualiza o LinkedIn (só guardado) e o usuário do GitHub; se o usuário mudou, busca linguagens e topics. */
    public PerfilPessoa atualizar(Pessoa p, String linkedin, String usuarioGithub) {
        String li = vazioParaNull(linkedin);
        String gh = usuarioDoGithub(vazioParaNull(usuarioGithub));
        if (li != null && !LINKEDIN.matcher(li).matches()) {
            throw new IllegalArgumentException("Link do LinkedIn inválido: use https://www.linkedin.com/in/...");
        }
        if (gh != null && !GITHUB.matcher(gh).matches()) {
            throw new IllegalArgumentException("Usuário do GitHub inválido");
        }
        jdbc.sql("UPDATE app.pessoa_perfil SET linkedin_url=?, github_usuario=?, atualizado_em=? WHERE pessoa=?")
                .params(li, gh, Instant.now().toEpochMilli(), p.name()).update();
        if (gh == null) {
            jdbc.sql("DELETE FROM app.pessoa_texto WHERE pessoa=? AND tipo=?").params(p.name(), TipoTexto.GITHUB.name())
                    .update();
        } else {
            try {
                var r = github.buscar(gh);
                gravarTexto(p, TipoTexto.GITHUB, String.join("\n", r.linguagens()) + "\n" + String.join("\n", r.topics()));
            } catch (IOException | RuntimeException e) {
                log.warn("GitHub: não consegui ler os repositórios de {}: {}", gh, e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return obter(p);
    }

    /** Aceita o usuário puro, "@usuario" ou o link do perfil (https://github.com/usuario/). */
    static String usuarioDoGithub(String valor) {
        if (valor == null) {
            return null;
        }
        String v = valor.strip().replaceFirst("(?i)^(https?://)?(www\\.)?github\\.com/", "").replaceFirst("^@", "");
        int barra = v.indexOf('/');
        if (barra >= 0) {
            v = v.substring(0, barra);
        }
        v = v.replaceFirst("[?#].*$", "");
        return v.isEmpty() ? null : v;
    }

    private void gravarTexto(Pessoa p, TipoTexto tipo, String texto) {
        long agora = Instant.now().toEpochMilli();
        jdbc.sql("DELETE FROM app.pessoa_texto WHERE pessoa=? AND tipo=?").params(p.name(), tipo.name()).update();
        jdbc.sql("INSERT INTO app.pessoa_texto (pessoa, tipo, texto, atualizado_em) VALUES (?,?,?,?)")
                .params(p.name(), tipo.name(), texto, agora).update();
        jdbc.sql("UPDATE app.pessoa_perfil SET atualizado_em=? WHERE pessoa=?").params(agora, p.name()).update();
    }

    private static String vazioParaNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
