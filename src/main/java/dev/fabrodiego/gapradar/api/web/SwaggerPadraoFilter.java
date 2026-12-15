package dev.fabrodiego.gapradar.api.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A documentação da API fica só em /docs. As páginas padrão do springdoc respondem 404;
 * os arquivos da interface (/swagger-ui/*.js e .css) continuam servidos, porque o /docs usa.
 */
@Component
public class SwaggerPadraoFilter extends OncePerRequestFilter {

    static final Set<String> REMOVIDAS = Set.of("/swagger-ui.html", "/swagger-ui/index.html", "/swagger-ui/");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        if (REMOVIDAS.contains(req.getRequestURI())) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        chain.doFilter(req, resp);
    }
}
