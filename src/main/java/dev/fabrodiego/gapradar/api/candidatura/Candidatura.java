package dev.fabrodiego.gapradar.api.candidatura;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Candidatura(Pessoa pessoa, Status status, Instant iniciadaEm, Instant concluidaEm) {

    public enum Status { INICIADA, CONCLUIDA }
}
