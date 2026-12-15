package dev.gutubir.radar.candidatura;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.gutubir.radar.pessoa.Pessoa;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Candidatura(Pessoa pessoa, Status status, Instant iniciadaEm, Instant concluidaEm) {

    public enum Status { INICIADA, CONCLUIDA }
}
