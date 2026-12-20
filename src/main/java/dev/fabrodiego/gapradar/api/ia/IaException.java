package dev.fabrodiego.gapradar.api.ia;

public class IaException extends RuntimeException {

    public IaException(String mensagem) {
        super(mensagem);
    }

    public IaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
