package dev.gutubir.radar.vaga;

import java.time.Instant;
import java.util.NoSuchElementException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Muda a situação de uma vaga (pela tela ou pela conferência de encerradas) sempre do mesmo jeito:
 * grava, registra a data na linha do tempo e avisa quem quiser saber.
 */
@Service
public class Etapas {

    /** Publicado depois de gravar. */
    public record Mudou(Vaga vaga, Status anterior) {}

    private final VagaRepository repo;
    private final ApplicationEventPublisher eventos;

    public Etapas(VagaRepository repo, ApplicationEventPublisher eventos) {
        this.repo = repo;
        this.eventos = eventos;
    }

    public Vaga mudar(String id, Status novo) {
        if (novo == null) {
            throw new IllegalArgumentException("Status inválido.");
        }
        Vaga v = repo.buscar(id).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada"));
        if (v.status() == novo) {
            return v;
        }
        Vaga mudada = v.comStatus(novo);
        repo.atualizar(mudada);
        repo.registrarEtapa(id, novo, Instant.now());
        eventos.publishEvent(new Mudou(mudada, v.status()));
        return mudada;
    }
}
