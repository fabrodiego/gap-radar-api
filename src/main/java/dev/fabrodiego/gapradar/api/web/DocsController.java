package dev.fabrodiego.gapradar.api.web;

import java.io.IOException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Swagger UI direto em /docs, sem redirecionar para /swagger-ui/index.html.
 * Os arquivos da interface vêm do springdoc (/swagger-ui/) e a especificação de /v3/api-docs.
 */
@RestController
public class DocsController {

    static final String PAGINA = """
            <!DOCTYPE html>
            <html lang="pt-BR">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1" />
              <title>GapRadar API</title>
              <link rel="icon" type="image/svg+xml" href="/docs/favicon.svg" />
              <link rel="stylesheet" href="/swagger-ui/swagger-ui.css" />
            </head>
            <body>
              <div id="swagger-ui"></div>
              <script src="/swagger-ui/swagger-ui-bundle.js"></script>
              <script src="/swagger-ui/swagger-ui-standalone-preset.js"></script>
              <script>
                window.ui = SwaggerUIBundle({
                  url: '/v3/api-docs',
                  dom_id: '#swagger-ui',
                  presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset],
                  layout: 'StandaloneLayout'
                });
              </script>
            </body>
            </html>
            """;

    @GetMapping(value = {"/docs", "/docs/"}, produces = MediaType.TEXT_HTML_VALUE)
    public String docs() {
        return PAGINA;
    }

    /** Favicon do GapRadar na documentação. Fica sob /docs porque o domínio da API só roteia /api, /docs e o Swagger. */
    @GetMapping(value = "/docs/favicon.svg", produces = "image/svg+xml")
    public ResponseEntity<byte[]> favicon() throws IOException {
        byte[] svg = new ClassPathResource("docs/favicon.svg").getContentAsByteArray();
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofDays(7))).body(svg);
    }

}
