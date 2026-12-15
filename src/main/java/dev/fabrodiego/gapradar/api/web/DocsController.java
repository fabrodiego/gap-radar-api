package dev.fabrodiego.gapradar.api.web;

import org.springframework.http.MediaType;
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
}
