package dev.fabrodiego.gapradar.api.pessoa;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Dicionário de skills de TI com sinônimos. {@link #extrair} devolve os nomes canônicos achados no texto. */
public final class SkillsDictionary {

    /** "nome canônico=sinônimo,sinônimo": o próprio nome já conta como sinônimo. */
    private static final String[] SKILLS = {
        "java", "kotlin", "spring=spring boot,spring framework,spring mvc,spring data", "hibernate,jpa",
        "maven", "gradle", "junit", "mockito", "python", "django", "flask", "fastapi", "pandas", "numpy",
        "javascript=js,ecmascript", "typescript=ts", "node=node.js,nodejs", "react=react.js,reactjs", "next.js=nextjs",
        "angular", "vue=vue.js,vuejs", "html", "css", "sass", "tailwind=tailwind css", "c#=csharp,c sharp",
        ".net=dotnet,asp.net", "c++=cpp", "php", "laravel", "ruby", "rails=ruby on rails", "golang=go lang", "rust",
        "swift", "flutter", "dart", "react native", "android", "ios",
        "sql", "postgres=postgresql,postgre", "mysql", "sql server=mssql,sqlserver", "oracle", "mongodb=mongo",
        "redis", "elasticsearch=elastic search", "h2", "flyway", "liquibase", "nosql",
        "docker", "kubernetes=k8s,k3s", "helm", "terraform", "ansible", "jenkins", "github actions", "gitlab ci",
        "ci/cd=cicd,ci cd,integracao continua", "git", "github", "gitlab", "linux", "bash=shell script,shell",
        "nginx", "aws=amazon web services", "azure", "gcp=google cloud", "cloudflare", "prometheus", "grafana",
        "kafka", "rabbitmq", "rest=restful,rest api,api rest", "graphql", "microsservicos=microservices,microservicos",
        "scrum", "kanban", "agile=agil,metodologias ageis", "jira", "power bi=powerbi", "tableau", "excel", "etl",
        "spark=apache spark", "airflow", "machine learning=aprendizado de maquina", "data science=ciencia de dados",
        "selenium", "cypress", "playwright", "postman", "jmeter", "testes automatizados=automacao de testes",
        "tdd", "bdd", "figma", "uml", "owasp", "oauth", "jwt", "redes=tcp/ip", "active directory", "vmware",
    };

    private static final Map<String, Pattern> REGRAS = new LinkedHashMap<>();

    static {
        for (String linha : SKILLS) {
            String[] partes = linha.split("=", 2);
            String[] nomes = partes[0].split(",", 2);
            String canonico = nomes[0];
            StringBuilder termos = new StringBuilder();
            adicionar(termos, canonico);
            if (nomes.length > 1) {
                adicionar(termos, nomes[1]);
            }
            if (partes.length > 1) {
                for (String sin : partes[1].split(",")) {
                    adicionar(termos, sin);
                }
            }
            REGRAS.put(canonico, Pattern.compile("(?<![a-z0-9])(?:" + termos + ")(?![a-z0-9+#])"));
        }
    }

    private SkillsDictionary() {}

    private static void adicionar(StringBuilder termos, String termo) {
        if (!termos.isEmpty()) {
            termos.append('|');
        }
        termos.append(Pattern.quote(normalizar(termo)).replace(" ", "\\E\\s+\\Q"));
    }

    public static Set<String> extrair(String texto) {
        Set<String> out = new TreeSet<>();
        String t = normalizar(texto);
        for (var e : REGRAS.entrySet()) {
            if (e.getValue().matcher(t).find()) {
                out.add(e.getKey());
            }
        }
        return out;
    }

    public static int tamanho() {
        return REGRAS.size();
    }

    private static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase()
                .replaceAll("[-_]", " ");
    }
}
