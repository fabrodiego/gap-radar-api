package dev.fabrodiego.gapradar.api.vaga;

/**
 * Área da vaga, classificada pelo collector (as regras ficam lá). Aqui só leio o código gravado em coleta.vaga.
 */
public enum Segmento {
    PROGRAMACAO, DADOS, QA, DEVOPS, INFRA, OUTRO;

    /** Código desconhecido (ou de uma versão antiga do collector) vira OUTRO, em vez de quebrar a leitura. */
    public static Segmento de(String codigo) {
        if (codigo == null) {
            return OUTRO;
        }
        try {
            return valueOf(codigo.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OUTRO;
        }
    }
}
