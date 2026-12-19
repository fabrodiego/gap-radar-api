package dev.fabrodiego.gapradar.api.coletor;

import java.util.Map;

/** O collector (HTTP interno, com o header X-Collector-Token). Interface para o teste usar um fake. */
public interface ColetorClient {

    /** POST /internal/coletar: 202 com {execucaoId}; 409 (já há uma rodando) vira {@link ColetorException}. */
    Map<String, Object> coletar();

    /**
     * GET /internal/execucoes/ultima: {id, inicio, fim, origem, novas, verificadas, encerradas, erros, rodando,
     * proximaEm}. Sem nenhuma execução ainda, vem só {rodando, proximaEm}.
     */
    Map<String, Object> ultimaExecucao();

    /** POST /internal/importar: a "Colar vaga". Devolve {id} da vaga criada. */
    Map<String, Object> importar(String texto, String url);
}
