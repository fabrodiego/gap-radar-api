package dev.fabrodiego.gapradar.api.coletor;

/** O collector respondeu com erro (ou não respondeu). {@code status} é o HTTP dele; 502 se estiver fora do ar. */
public class ColetorException extends RuntimeException {

    private final int status;

    public ColetorException(int status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
