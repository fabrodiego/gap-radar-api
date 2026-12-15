package dev.gutubir.radar.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * O index.html nunca fica em cache (o Safari do iPhone guardava a versão antiga do front).
 * Os arquivos de /assets têm hash no nome, então podem ficar em cache por um ano.
 */
@Component
public class CacheFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        String uri = req.getRequestURI();
        if (uri.startsWith("/assets/")) {
            resp.setHeader("Cache-Control", "public, max-age=31536000, immutable");
        } else if (!uri.startsWith("/api/") && !uri.startsWith("/actuator")) {
            resp.setHeader("Cache-Control", "no-cache");
        }
        chain.doFilter(req, resp);
    }
}
