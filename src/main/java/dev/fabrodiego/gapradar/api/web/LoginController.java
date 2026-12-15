package dev.fabrodiego.gapradar.api.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Login por cookie (o Basic não funciona no app aberto pela tela inicial do iPhone). */
@RestController
@RequestMapping("/api")
public class LoginController {

    public record LoginPedido(String senha) {}

    private final SessaoAcesso sessao;

    public LoginController(SessaoAcesso sessao) {
        this.sessao = sessao;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody LoginPedido pedido, HttpServletRequest req) {
        String ip = SessaoAcesso.ip(req);
        if (sessao.bloqueado(ip)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("erro", "bloqueado"));
        }
        if (!sessao.senhaCerta(pedido.senha())) {
            sessao.registrarErro(ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("erro", "senha"));
        }
        sessao.limparErros(ip);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessao.cookieNovo().toString()).build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessao.cookieApagado().toString()).build();
    }
}
