package dev.fabrodiego.gapradar.api.candidatura;

import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.pessoa.SkillsDictionary;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Compara as skills que a vaga pede (achadas no título e na descrição) com as de cada pessoa.
 * As skills da vaga ficam em cache por id (refeitas se o texto mudar) para a lista não refazer as regex.
 */
@Service
public class MatchService {

    public record Detalhe(Pessoa pessoa, int nota, List<String> atende, List<String> faltam) {}

    public record Resumo(Pessoa pessoa, int nota) {}

    private record Cache(int hash, Set<String> skills) {}

    private final PessoaService pessoas;
    private final Map<String, Cache> requisitos = new ConcurrentHashMap<>();

    public MatchService(PessoaService pessoas) {
        this.pessoas = pessoas;
    }

    /** nota = atende / total x 100; sem nenhuma skill reconhecida na vaga a nota é 0. */
    public static Detalhe calcular(Pessoa pessoa, Set<String> requisitos, Set<String> skillsDaPessoa) {
        List<String> atende = new ArrayList<>();
        List<String> faltam = new ArrayList<>();
        for (String r : new TreeSet<>(requisitos)) {
            (skillsDaPessoa.contains(r) ? atende : faltam).add(r);
        }
        int nota = requisitos.isEmpty() ? 0 : Math.round(atende.size() * 100f / requisitos.size());
        return new Detalhe(pessoa, nota, atende, faltam);
    }

    public Set<String> requisitos(Vaga v) {
        String texto = v.titulo() + "\n" + (v.descricao() == null ? "" : v.descricao());
        int hash = texto.hashCode();
        Cache c = requisitos.get(v.id());
        if (c == null || c.hash() != hash) {
            c = new Cache(hash, SkillsDictionary.extrair(texto));
            requisitos.put(v.id(), c);
        }
        return c.skills();
    }

    public List<Detalhe> detalhe(Vaga v) {
        return detalhe(v, skillsPorPessoa());
    }

    /** Para a lista: as skills das pessoas são lidas uma vez e passadas a cada vaga. */
    public List<Detalhe> detalhe(Vaga v, Map<Pessoa, Set<String>> skills) {
        Set<String> req = requisitos(v);
        return skills.entrySet().stream().map(e -> calcular(e.getKey(), req, e.getValue())).toList();
    }

    public Map<Pessoa, Set<String>> skillsPorPessoa() {
        Map<Pessoa, Set<String>> out = new EnumMap<>(Pessoa.class);
        for (Pessoa p : Pessoa.values()) {
            out.put(p, pessoas.obter(p).skills().stream().map(s -> s.nome()).collect(Collectors.toSet()));
        }
        return out;
    }
}
