package dev.fabrodiego.gapradar.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class DocsControllerTest {

    @Test
    void docsServeASwaggerUiSemRedirecionar() {
        String html = new DocsController().docs();
        assertThat(html).contains("/v3/api-docs").contains("/swagger-ui/swagger-ui-bundle.js")
                .contains("<title>GapRadar API</title>");
    }

    @Test
    void docsTemFaviconDoProjeto() throws Exception {
        assertThat(new DocsController().docs()).contains("/docs/favicon.svg");
        assertThat(new String(new DocsController().favicon().getBody())).contains("GapRadar");
    }

    @Test
    void paginaPadraoDoSwaggerFoiRetirada() throws Exception {
        for (String uri : new String[] {"/swagger-ui.html", "/swagger-ui/index.html"}) {
            var resp = new MockHttpServletResponse();
            new SwaggerPadraoFilter().doFilter(new MockHttpServletRequest("GET", uri), resp, new MockFilterChain());
            assertThat(resp.getStatus()).isEqualTo(404);
        }
        var js = new MockHttpServletResponse();
        new SwaggerPadraoFilter().doFilter(new MockHttpServletRequest("GET", "/swagger-ui/swagger-ui-bundle.js"), js,
                new MockFilterChain());
        assertThat(js.getStatus()).isEqualTo(200);
    }
}
