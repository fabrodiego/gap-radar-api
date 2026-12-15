package dev.fabrodiego.gapradar.api.vaga;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SegmentoTest {

    @Test
    void codigoConhecidoDesconhecidoOuNulo() {
        assertThat(Segmento.de("PROGRAMACAO")).isEqualTo(Segmento.PROGRAMACAO);
        assertThat(Segmento.de(" dados ")).isEqualTo(Segmento.DADOS);
        assertThat(Segmento.de("ANALISTA_SISTEMAS")).isEqualTo(Segmento.OUTRO);
        assertThat(Segmento.de(null)).isEqualTo(Segmento.OUTRO);
    }
}
