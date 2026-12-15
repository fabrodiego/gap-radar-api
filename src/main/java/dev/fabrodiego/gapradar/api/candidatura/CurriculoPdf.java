package dev.fabrodiego.gapradar.api.candidatura;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService.PerfilPessoa;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Currículo em PDF para ATS: uma coluna, só texto (sem tabelas nem imagens), na ordem nome, links, resumo,
 * skills que a vaga pede e a pessoa tem, outras skills e experiência.
 */
final class CurriculoPdf {

    private CurriculoPdf() {}

    static byte[] gerar(PerfilPessoa perfil, String curriculo, Vaga vaga, Set<String> requisitos) {
        Set<String> tem = new TreeSet<>();
        perfil.skills().forEach(s -> tem.add(s.nome()));
        List<String> daVaga = tem.stream().filter(requisitos::contains).toList();
        List<String> outras = tem.stream().filter(s -> !requisitos.contains(s)).toList();

        StringBuilder h = new StringBuilder("""
                <html><head><meta charset="UTF-8"/><style>
                body { font-family: sans-serif; font-size: 11pt; margin: 0; }
                h1 { font-size: 20pt; margin: 0 0 4pt 0; }
                h2 { font-size: 13pt; margin: 14pt 0 4pt 0; }
                p { margin: 0 0 4pt 0; }
                </style></head><body>
                """);
        h.append("<h1>").append(esc(perfil.nome())).append("</h1>");
        if (perfil.linkedin() != null) {
            h.append("<p>LinkedIn: ").append(esc(perfil.linkedin())).append("</p>");
        }
        if (perfil.github() != null) {
            h.append("<p>GitHub: https://github.com/").append(esc(perfil.github())).append("</p>");
        }
        h.append("<h2>Resumo</h2><p>").append(esc(resumo(vaga, daVaga))).append("</p>");
        if (!daVaga.isEmpty()) {
            h.append("<h2>Skills da vaga</h2><p>").append(esc(String.join(", ", daVaga))).append("</p>");
        }
        if (!outras.isEmpty()) {
            h.append("<h2>Outras skills</h2><p>").append(esc(String.join(", ", outras))).append("</p>");
        }
        if (curriculo != null && !curriculo.isBlank()) {
            h.append("<h2>Experiência</h2>");
            for (String linha : curriculo.split("\\R")) {
                if (!linha.isBlank()) {
                    h.append("<p>").append(esc(linha.strip())).append("</p>");
                }
            }
        }
        h.append("</body></html>");
        try (var out = new ByteArrayOutputStream()) {
            var b = new PdfRendererBuilder();
            b.useFastMode();
            b.withHtmlContent(h.toString(), null);
            b.toStream(out);
            b.run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Não consegui gerar o PDF: " + e.getMessage(), e);
        }
    }

    private static String resumo(Vaga v, List<String> daVaga) {
        String alvo = "Candidatura à vaga de " + v.titulo()
                + (v.empresa() == null || v.empresa().isBlank() ? "" : " na " + v.empresa()) + ".";
        return daVaga.isEmpty() ? alvo : alvo + " Experiência com " + String.join(", ", daVaga) + ".";
    }

    private static String esc(String s) {
        // só as 5 entidades do XML: o renderizador lê XHTML e não conhece &agrave; etc.
        return (s == null ? "" : s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
