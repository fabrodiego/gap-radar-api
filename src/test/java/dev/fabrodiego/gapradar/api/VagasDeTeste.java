package dev.fabrodiego.gapradar.api;

import dev.fabrodiego.gapradar.api.vaga.Segmento;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Cria vagas em memória e as grava em coleta.vaga (o papel do collector nos testes). */
public final class VagasDeTeste {

    private VagasDeTeste() {}

    public static Vaga nova(String fonte, String titulo, String empresa, String cidade, String uf, String modelo,
            String url, String descricao, Instant publicadaEm) {
        return new Vaga(Integer.toHexString((fonte + url).hashCode()), fonte, titulo, empresa, cidade, uf, modelo, url,
                descricao, publicadaEm, Instant.now(), java.util.List.of(), java.util.List.of(), null,
                java.util.List.of(), null, Segmento.PROGRAMACAO, true);
    }

    public static Vaga inserir(DataSource ds, Vaga v) {
        JdbcClient.create(ds).sql("""
                INSERT INTO coleta.vaga (id, fonte, titulo, empresa, cidade, uf, modelo, url, descricao, publicada_em,
                  coletada_em, segmento, aberta) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)""")
                .params(v.id(), v.fonte(), v.titulo(), v.empresa(), v.cidade(), v.uf(), v.modelo(), v.url(),
                        v.descricao(), v.publicadaEm() == null ? null : v.publicadaEm().toEpochMilli(),
                        v.coletadaEm().toEpochMilli(), v.segmento().name(), v.aberta())
                .update();
        return v;
    }

    public static Vaga comSegmento(Vaga v, Segmento s) {
        return new Vaga(v.id(), v.fonte(), v.titulo(), v.empresa(), v.cidade(), v.uf(), v.modelo(), v.url(),
                v.descricao(), v.publicadaEm(), v.coletadaEm(), v.obrigatorias(), v.desejaveis(), v.faixa(),
                v.faltando(), v.status(), s, v.aberta());
    }

    public static Vaga encerrada(Vaga v) {
        return new Vaga(v.id(), v.fonte(), v.titulo(), v.empresa(), v.cidade(), v.uf(), v.modelo(), v.url(),
                v.descricao(), v.publicadaEm(), v.coletadaEm(), v.obrigatorias(), v.desejaveis(), v.faixa(),
                v.faltando(), v.status(), v.segmento(), false);
    }
}
