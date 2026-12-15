package dev.fabrodiego.gapradar.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocsControllerTest {

    @Test
    void docsServeASwaggerUiSemRedirecionar() {
        String html = new DocsController().docs();
        assertThat(html).contains("/v3/api-docs").contains("/swagger-ui/swagger-ui-bundle.js")
                .contains("<title>GapRadar API</title>");
    }
}
