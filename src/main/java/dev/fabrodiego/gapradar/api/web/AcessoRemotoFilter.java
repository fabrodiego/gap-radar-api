package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.Segredos;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Acesso de fora do computador (por um túnel ou proxy): o Radar tem dados pessoais (perfil, currículos),
 * então quem chega pelo túnel precisa da senha RADAR_SENHA do ambiente (RADAR_SENHA) ou do .env. Sem a senha configurada, o acesso de fora fica
 * fechado. No próprio computador (localhost, sem passar por túnel) nada muda.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AcessoRemotoFilter extends OncePerRequestFilter {

    private final Path env;
    private final SessaoAcesso sessao;

    @Autowired
    public AcessoRemotoFilter(@Value("${radar.home:.}") String home, SessaoAcesso sessao) {
        this.env = Path.of(home, ".env");
        this.sessao = sessao;
    }

    public AcessoRemotoFilter(String home) {
        this(home, new SessaoAcesso(home));
    }

    /** O cloudflared e outros túneis/proxies acrescentam estes cabeçalhos; o navegador local não. */
    static boolean deFora(HttpServletRequest req) {
        return req.getHeader("Cf-Connecting-IP") != null || req.getHeader("X-Forwarded-For") != null
                || !"127.0.0.1".equals(req.getRemoteAddr()) && !"0:0:0:0:0:0:0:1".equals(req.getRemoteAddr());
    }

    /**
     * Ficam livres: o health check (sonda do orquestrador), a casca do app (página, assets, manifest, ícones) e o
     * login/logout. Tudo isso não carrega dados pessoais; o resto exige senha quando vem de fora.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return livre(req.getRequestURI());
    }

    static boolean livre(String p) {
        if (p.contains("..") || p.contains("//")) {
            return false;
        }
        return p.startsWith("/actuator/health") || p.equals("/") || p.equals("/index.html")
                || p.startsWith("/assets/") || p.equals("/manifest.webmanifest") || p.startsWith("/favicon")
                || p.equals("/api/login") || p.equals("/api/logout")
                // documentação da API: só descreve os endpoints, que continuam exigindo login
                || p.equals("/docs") || p.startsWith("/docs/") || p.startsWith("/swagger-ui/") || p.startsWith("/v3/api-docs")
                || p.indexOf('/', 1) < 0 && (p.endsWith(".png") || p.endsWith(".svg"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        if (!deFora(req)) {
            chain.doFilter(req, resp);
            return;
        }
        String senha = Segredos.ler(env, "RADAR_SENHA");
        if (senha == null || senha.isBlank()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Acesso de fora desligado: falta RADAR_SENHA");
            return;
        }
        if (!senhaCerta(req.getHeader("Authorization"), senha) && !sessao.cookieValido(req)) {
            // sem WWW-Authenticate: o navegador não abre o prompt, a tela mostra o login
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.setContentType("application/json");
            resp.setCharacterEncoding("UTF-8");
            resp.getWriter().write("{\"erro\":\"login\"}");
            return;
        }
        chain.doFilter(req, resp);
    }

    /** Basic com qualquer usuário e a senha do ambiente (RADAR_SENHA) ou do .env, comparada em tempo constante. */
    static boolean senhaCerta(String authorization, String senha) {
        if (authorization == null || !authorization.startsWith("Basic ")) {
            return false;
        }
        try {
            String par = new String(Base64.getDecoder().decode(authorization.substring(6).strip()),
                    StandardCharsets.UTF_8);
            String recebida = par.substring(par.indexOf(':') + 1);
            return MessageDigest.isEqual(recebida.getBytes(StandardCharsets.UTF_8),
                    senha.getBytes(StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
