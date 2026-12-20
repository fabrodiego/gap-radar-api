package dev.fabrodiego.gapradar.api.preparar;

import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.pessoa.TipoTexto;
import dev.fabrodiego.gapradar.api.tech.DicionarioTech;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * A regra de ouro da IA: nenhum texto gerado cita tecnologia que não está no perfil da pessoa. O perfil é tudo o que
 * ela guardou (currículo, PDF do LinkedIn, GitHub) e as skills tiradas desses textos. Texto que viola a regra é
 * descartado, e quem pediu o texto segue sem IA (PDF ATS simples, rascunho com [COMPLETAR]).
 */
@Component
public class ChecagemVerdade {

    private static final Logger log = LoggerFactory.getLogger(ChecagemVerdade.class);

    private final DicionarioTech dicionario;
    private final PessoaService pessoas;

    public ChecagemVerdade(DicionarioTech dicionario, PessoaService pessoas) {
        this.dicionario = dicionario;
        this.pessoas = pessoas;
    }

    /** O texto, se ele só cita tecnologias do perfil da pessoa; vazio se cita alguma que ela não tem. */
    public Optional<String> aprovar(String texto, Pessoa pessoa) {
        List<String> fora = foraDoPerfil(texto, pessoa);
        if (!fora.isEmpty()) {
            log.info("Texto gerado para {} descartado: cita {} fora do perfil", pessoa, fora);
            return Optional.empty();
        }
        return Optional.ofNullable(texto);
    }

    /** Tecnologias citadas no texto que não estão no perfil guardado da pessoa. */
    public List<String> foraDoPerfil(String texto, Pessoa pessoa) {
        List<String> perfil = new ArrayList<>();
        for (TipoTexto tipo : TipoTexto.values()) {
            pessoas.texto(pessoa, tipo).ifPresent(perfil::add);
        }
        pessoas.obter(pessoa).skills().forEach(s -> perfil.add(s.nome()));
        return foraDoPerfil(texto, perfil);
    }

    /** Tecnologias citadas no texto que não aparecem em nenhum dos textos do perfil, pelo mesmo dicionário. */
    List<String> foraDoPerfil(String texto, Collection<String> textosDoPerfil) {
        Set<String> conhecidas = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String t : textosDoPerfil) {
            conhecidas.addAll(dicionario.canonicas(t));
            if (dicionario.conhece(dicionario.canonizar(t))) {
                conhecidas.add(dicionario.canonizar(t)); // skill solta ("Postgres" vira PostgreSQL)
            }
        }
        return dicionario.canonicas(texto).stream().filter(t -> !conhecidas.contains(t)).toList();
    }
}
