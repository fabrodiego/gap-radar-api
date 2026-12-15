package dev.fabrodiego.gapradar.api.match;

import dev.fabrodiego.gapradar.api.vaga.Faixa;
import java.util.List;

public record Classificacao(Faixa faixa, List<String> faltando, List<String> emEstudo) {}
