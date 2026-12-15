package dev.fabrodiego.gapradar.api.util;

import java.text.Normalizer;
import java.util.Locale;

/** Utilitários de texto de texto. */
public final class Textos {

    private Textos() {}

    /** Minúsculas e sem acentos, para comparar palavras. */
    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
