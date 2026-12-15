package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.Segredos;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Login por cookie com a mesma senha RADAR_SENHA. O valor do cookie é stateless:
 * {@code expiraEm + "." + HMAC-SHA256(expiraEm)}, com a chave derivada da senha (trocar a senha derruba as sessões).
 * Também guarda em memória os erros de senha por IP para bloquear força bruta.
 */
@Component
public class SessaoAcesso {

    public static final String COOKIE = "radar_sessao";
    static final Duration VALIDADE = Duration.ofDays(90);
    static final int MAX_ERROS = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(10);

    private record Erros(int quantidade, Instant bloqueadoAte) {}

    private final Path env;
    private final Clock relogio;
    private final Map<String, Erros> erros = new ConcurrentHashMap<>();

    @Autowired
    public SessaoAcesso(@Value("${radar.home:.}") String home) {
        this(home, Clock.systemUTC());
    }

    SessaoAcesso(String home, Clock relogio) {
        this.env = Path.of(home, ".env");
        this.relogio = relogio;
    }

    /** A RADAR_SENHA do ambiente ou do .env; null se não estiver configurada. */
    String senha() {
        String s = Segredos.ler(env, "RADAR_SENHA");
        return s == null || s.isBlank() ? null : s;
    }

    /** Compara em tempo constante (pelos hashes, para não vazar nem o tamanho). */
    static boolean igual(String a, String b) {
        return MessageDigest.isEqual(sha(a), sha(b));
    }

    boolean senhaCerta(String recebida) {
        String senha = senha();
        return senha != null && recebida != null && igual(recebida, senha);
    }

    /** O IP de quem pediu: o Cf-Connecting-IP quando vem pelo túnel. */
    static String ip(HttpServletRequest req) {
        String cf = req.getHeader("Cf-Connecting-IP");
        return cf != null && !cf.isBlank() ? cf.strip() : req.getRemoteAddr();
    }

    // ---- cookie ----

    String novoToken() {
        long expira = relogio.instant().plus(VALIDADE).getEpochSecond();
        return expira + "." + hmac(Long.toString(expira));
    }

    public ResponseCookie cookieNovo() {
        return base(novoToken(), VALIDADE);
    }

    public ResponseCookie cookieApagado() {
        return base("", Duration.ZERO);
    }

    private static ResponseCookie base(String valor, Duration idade) {
        return ResponseCookie.from(COOKIE, valor).httpOnly(true).secure(true).sameSite("Lax").path("/")
                .maxAge(idade).build();
    }

    boolean cookieValido(HttpServletRequest req) {
        if (req.getCookies() == null) {
            return false;
        }
        for (Cookie c : req.getCookies()) {
            if (COOKIE.equals(c.getName())) {
                return tokenValido(c.getValue());
            }
        }
        return false;
    }

    boolean tokenValido(String token) {
        if (token == null || senha() == null) {
            return false;
        }
        int ponto = token.indexOf('.');
        if (ponto <= 0) {
            return false;
        }
        String exp = token.substring(0, ponto);
        boolean macOk = MessageDigest.isEqual(hmac(exp).getBytes(StandardCharsets.UTF_8),
                token.substring(ponto + 1).getBytes(StandardCharsets.UTF_8));
        try {
            return macOk && Long.parseLong(exp) > relogio.instant().getEpochSecond();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private String hmac(String texto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(sha("radar-sessao|" + senha()), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] sha(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- força bruta ----

    boolean bloqueado(String ip) {
        Erros e = erros.get(ip);
        return e != null && e.bloqueadoAte() != null && e.bloqueadoAte().isAfter(relogio.instant());
    }

    void registrarErro(String ip) {
        Instant agora = relogio.instant();
        if (erros.size() > 1000) {
            erros.values().removeIf(e -> e.bloqueadoAte() != null && !e.bloqueadoAte().isAfter(agora));
        }
        erros.merge(ip, new Erros(1, null), (antigo, novo) -> {
            int n = (antigo.bloqueadoAte() != null && !antigo.bloqueadoAte().isAfter(agora) ? 0 : antigo.quantidade()) + 1;
            return n >= MAX_ERROS ? new Erros(0, agora.plus(BLOQUEIO)) : new Erros(n, null);
        });
    }

    void limparErros(String ip) {
        erros.remove(ip);
    }
}
