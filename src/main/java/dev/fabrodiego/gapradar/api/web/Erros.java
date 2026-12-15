package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.coletor.ColetorException;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros viram {"erro": "mensagem"} para a tela mostrar. */
@RestControllerAdvice
public class Erros {

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<Map<String, String>> naoEncontrado(NoSuchElementException e) {
        return corpo(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** Erro do collector (409 já rodando, 422 vaga bloqueada...) repassado como veio; fora do ar vira 502. */
    @ExceptionHandler(ColetorException.class)
    ResponseEntity<Map<String, String>> coletor(ColetorException e) {
        int s = e.status() >= 400 && e.status() < 500 ? e.status() : HttpStatus.BAD_GATEWAY.value();
        return ResponseEntity.status(s).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalido(IllegalArgumentException e) {
        return corpo(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    private static ResponseEntity<Map<String, String>> corpo(HttpStatus s, String msg) {
        return ResponseEntity.status(s).body(Map.of("erro", msg == null ? s.getReasonPhrase() : msg));
    }
}
