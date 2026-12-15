package dev.fabrodiego.gapradar.api.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class LoginTest {

    /** Relógio que o teste avança. */
    static class RelogioMutavel extends Clock {
        Instant agora = Instant.parse("2026-12-15T12:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    @TempDir
    Path home;

    RelogioMutavel relogio = new RelogioMutavel();
    SessaoAcesso sessao;
    AcessoRemotoFilter filtro;
    MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(home.resolve(".env"), "RADAR_SENHA=s3nh4-boa\n");
        sessao = new SessaoAcesso(home.toString(), relogio);
        filtro = new AcessoRemotoFilter(home.toString(), sessao);
        mvc = MockMvcBuilders.standaloneSetup(new LoginController(sessao)).build();
    }

    MockHttpServletRequest deFora(String uri, Cookie cookie) {
        var req = new MockHttpServletRequest("GET", uri);
        req.setRemoteAddr("127.0.0.1");
        req.addHeader("Cf-Connecting-IP", "200.1.2.3");
        if (cookie != null) {
            req.setCookies(cookie);
        }
        return req;
    }

    MockHttpServletResponse passar(MockHttpServletRequest req) throws Exception {
        var resp = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filtro.doFilter(req, resp, chain);
        if (chain.getRequest() != null) {
            resp.setStatus(200);
        }
        return resp;
    }

    @Test
    void loginCertoDefineOCookieSeguro() throws Exception {
        var r = mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"senha\":\"s3nh4-boa\"}")).andExpect(status().isNoContent())
                .andExpect(header().exists("Set-Cookie")).andReturn().getResponse();
        String c = r.getHeader("Set-Cookie");
        assertThat(c).startsWith("radar_sessao=").contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/",
                "Max-Age=7776000");
    }

    @Test
    void loginErradoRetorna401SemCookie() throws Exception {
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"errada\"}"))
                .andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void depoisDeCincoErrosOIpFicaBloqueadoPorDezMinutos() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"x\"}")
                    .header("Cf-Connecting-IP", "9.9.9.9")).andExpect(status().isUnauthorized());
        }
        var certa = post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"s3nh4-boa\"}");
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"s3nh4-boa\"}")
                .header("Cf-Connecting-IP", "9.9.9.9")).andExpect(status().isTooManyRequests());
        // outro IP não é afetado
        mvc.perform(certa.header("Cf-Connecting-IP", "8.8.8.8")).andExpect(status().isNoContent());
        relogio.agora = relogio.agora.plus(Duration.ofMinutes(10)).plusSeconds(1);
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"s3nh4-boa\"}")
                .header("Cf-Connecting-IP", "9.9.9.9")).andExpect(status().isNoContent());
    }

    @Test
    void logoutApagaOCookie() throws Exception {
        mvc.perform(post("/api/logout")).andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
    }

    @Test
    void cookieValidoLiberaAApi() throws Exception {
        var c = new Cookie(SessaoAcesso.COOKIE, sessao.novoToken());
        assertThat(passar(deFora("/api/vagas", c)).getStatus()).isEqualTo(200);
    }

    @Test
    void cookieAdulteradoOuDeOutraSenhaNaoVale() throws Exception {
        String token = sessao.novoToken();
        String exp = token.substring(0, token.indexOf('.'));
        long maisLongo = Long.parseLong(exp) + 1000;
        assertThat(sessao.tokenValido(maisLongo + token.substring(token.indexOf('.')))).isFalse();
        assertThat(sessao.tokenValido(exp + ".00")).isFalse();
        assertThat(sessao.tokenValido("lixo")).isFalse();
        assertThat(sessao.tokenValido(null)).isFalse();
        Files.writeString(home.resolve(".env"), "RADAR_SENHA=outra-senha\n");
        assertThat(sessao.tokenValido(token)).isFalse();
    }

    @Test
    void cookieExpiradoNaoVale() throws Exception {
        String token = sessao.novoToken();
        assertThat(sessao.tokenValido(token)).isTrue();
        relogio.agora = relogio.agora.plus(Duration.ofDays(91));
        assertThat(sessao.tokenValido(token)).isFalse();
    }

    @Test
    void semAutenticacaoVem401EmJsonSemWwwAuthenticate() throws Exception {
        var r = passar(deFora("/api/vagas", null));
        assertThat(r.getStatus()).isEqualTo(401);
        assertThat(r.getContentAsString()).isEqualTo("{\"erro\":\"login\"}");
        assertThat(r.getContentType()).startsWith("application/json");
        assertThat(r.getHeader("WWW-Authenticate")).isNull();
        assertThat(passar(deFora("/api/vagas", new Cookie(SessaoAcesso.COOKIE, "1.abc"))).getStatus()).isEqualTo(401);
    }

    @Test
    void rotasLivresNaoPedemAutenticacao() throws Exception {
        for (String uri : new String[] {"/", "/index.html", "/assets/app.js", "/manifest.webmanifest", "/icon.png",
            "/logo.svg", "/favicon.ico", "/actuator/health", "/api/login"}) {
            assertThat(passar(deFora(uri, null)).getStatus()).as(uri).isEqualTo(200);
        }
        for (String uri : new String[] {"/api/vagas", "/api/perfis", "/assets/../api/vagas", "/x/icon.png"}) {
            assertThat(passar(deFora(uri, null)).getStatus()).as(uri).isEqualTo(401);
        }
    }

    @Test
    void basicContinuaValendo() throws Exception {
        var req = deFora("/api/vagas", null);
        req.addHeader("Authorization", "Basic "
                + java.util.Base64.getEncoder().encodeToString("u:s3nh4-boa".getBytes()));
        assertThat(passar(req).getStatus()).isEqualTo(200);
    }
}
