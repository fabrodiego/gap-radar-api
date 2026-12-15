package dev.fabrodiego.gapradar.api.vaga;

import java.time.Instant;
import java.util.List;

/**
 * Uma vaga coletada (lida de coleta.vaga, que é do collector). {@code modelo} é "remoto", "hibrido", "presencial"
 * ou "exterior" (remota de fora, aberta a quem mora no Brasil: a "vaga gringa").
 * {@code obrigatorias}, {@code desejaveis}, {@code faixa} e {@code faltando} são calculados na leitura, com o perfil
 * atual; {@code status} vem de app.vaga_situacao (sem linha é NOVA, e ENCERRADA se a empresa tirou a vaga do ar).
 * Listas nunca são null.
 */
public record Vaga(
        String id,
        String fonte,
        String titulo,
        String empresa,
        String cidade,
        String uf,
        String modelo,
        String url,
        String descricao,
        Instant publicadaEm,
        Instant coletadaEm,
        List<String> obrigatorias,
        List<String> desejaveis,
        Faixa faixa,
        List<String> faltando,
        Status status,
        Segmento segmento,
        boolean aberta) {

    public Vaga {
        obrigatorias = obrigatorias == null ? List.of() : List.copyOf(obrigatorias);
        desejaveis = desejaveis == null ? List.of() : List.copyOf(desejaveis);
        faltando = faltando == null ? List.of() : List.copyOf(faltando);
        status = status == null ? Status.NOVA : status;
        segmento = segmento == null ? Segmento.OUTRO : segmento;
    }

    public Vaga comClassificacao(List<String> obrigatorias, List<String> desejaveis, Faixa faixa, List<String> faltando) {
        return new Vaga(id, fonte, titulo, empresa, cidade, uf, modelo, url, descricao, publicadaEm, coletadaEm,
                obrigatorias, desejaveis, faixa, faltando, status, segmento, aberta);
    }

    public Vaga comStatus(Status novo) {
        return new Vaga(id, fonte, titulo, empresa, cidade, uf, modelo, url, descricao, publicadaEm, coletadaEm,
                obrigatorias, desejaveis, faixa, faltando, novo, segmento, aberta);
    }
}
