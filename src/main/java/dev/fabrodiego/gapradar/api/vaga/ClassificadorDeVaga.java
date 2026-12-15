package dev.fabrodiego.gapradar.api.vaga;

import dev.fabrodiego.gapradar.api.match.Classificacao;
import dev.fabrodiego.gapradar.api.match.Classificador;
import dev.fabrodiego.gapradar.api.perfil.Perfil;
import dev.fabrodiego.gapradar.api.perfil.PerfilService;
import dev.fabrodiego.gapradar.api.tech.ExtratorTech;
import dev.fabrodiego.gapradar.api.tech.Requisitos;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Calcula na leitura o que depende do perfil: obrigatórias, desejáveis, faixa e o que falta. Os requisitos
 * (a parte cara, por causa das regex) ficam em cache por vaga e são refeitos se o texto mudar; a faixa é
 * recalculada sempre, então editar o perfil.yaml vale na hora.
 */
@Component
public class ClassificadorDeVaga {

    private record Cache(int hash, Requisitos requisitos) {}

    private final ExtratorTech extrator;
    private final Classificador classificador;
    private final PerfilService perfis;
    private final Map<String, Cache> requisitos = new ConcurrentHashMap<>();

    public ClassificadorDeVaga(ExtratorTech extrator, Classificador classificador, PerfilService perfis) {
        this.extrator = extrator;
        this.classificador = classificador;
        this.perfis = perfis;
    }

    public List<Vaga> aplicar(List<Vaga> vagas) {
        Perfil perfil = perfilOuNull();
        return vagas.stream().map(v -> aplicar(v, perfil)).toList();
    }

    public Vaga aplicar(Vaga v) {
        return aplicar(v, perfilOuNull());
    }

    private Vaga aplicar(Vaga v, Perfil perfil) {
        String texto = v.titulo() + "\n" + (v.descricao() == null ? "" : v.descricao());
        int hash = texto.hashCode();
        Cache c = requisitos.get(v.id());
        if (c == null || c.hash() != hash) {
            c = new Cache(hash, extrator.extrair(texto));
            requisitos.put(v.id(), c);
        }
        Requisitos req = c.requisitos();
        if (perfil == null) {
            return v.comClassificacao(req.obrigatorias(), req.desejaveis(), null, List.of());
        }
        Classificacao cl = classificador.classificar(req, perfil);
        return v.comClassificacao(req.obrigatorias(), req.desejaveis(), cl.faixa(), cl.faltando());
    }

    private Perfil perfilOuNull() {
        try {
            return perfis.atual();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
