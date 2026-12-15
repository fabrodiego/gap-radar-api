package dev.fabrodiego.gapradar.api.pessoa;

/** Os dois perfis fixos do Radar. */
public enum Pessoa {
    DIEGO, RAFAEL;

    public static Pessoa de(String texto) {
        try {
            return valueOf(texto.strip().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new java.util.NoSuchElementException("Pessoa desconhecida: " + texto);
        }
    }
}
