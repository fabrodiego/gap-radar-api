package dev.fabrodiego.gapradar.api.pessoa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.web.Erros;
import dev.fabrodiego.gapradar.api.web.PessoaController;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class PessoaControllerTest {

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        GithubRepos fake = u -> new GithubRepos.Resumo(List.of("Python", "Java"), List.of("docker", "spring-boot"));
        var service = new PessoaService(BancoDeTeste.novo(), fake);
        mvc = MockMvcBuilders.standaloneSetup(new PessoaController(service)).setControllerAdvice(new Erros()).build();
    }

    static byte[] pdf(String texto) throws Exception {
        try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            var page = new PDPage();
            doc.addPage(page);
            try (var cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(texto);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void comecaComOsDoisPerfisFixosVazios() throws Exception {
        mvc.perform(get("/api/perfis")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].pessoa").value("DIEGO")).andExpect(jsonPath("$[1].pessoa").value("RAFAEL"));
        mvc.perform(get("/api/perfis/ninguem")).andExpect(status().isNotFound());
    }

    @Test
    void uploadDoCurriculoExtraiTextoESkills() throws Exception {
        var arq = new MockMultipartFile("arquivo", "cv.pdf", "application/pdf", pdf("Desenvolvedor Java com Docker e SQL"));
        mvc.perform(multipart("/api/perfis/diego/curriculo").file(arq)).andExpect(status().isOk())
                .andExpect(jsonPath("$.curriculoEm").isNotEmpty()).andExpect(jsonPath("$.linkedinPdfEm").doesNotExist())
                .andExpect(jsonPath("$.skills[?(@.nome=='java')].origem").value(org.hamcrest.Matchers.contains("CURRICULO")))
                .andExpect(jsonPath("$.skills[?(@.nome=='docker')]").exists());
        mvc.perform(get("/api/perfis/RAFAEL")).andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void curriculoELinkedinPdfSaoGuardadosPorTipoEUnidosNasSkills() throws Exception {
        mvc.perform(multipart("/api/perfis/DIEGO/curriculo")
                .file(new MockMultipartFile("arquivo", "cv.pdf", "application/pdf", pdf("Java e Git"))));
        mvc.perform(multipart("/api/perfis/DIEGO/curriculo").param("tipo", "LINKEDIN_PDF")
                .file(new MockMultipartFile("arquivo", "profile.pdf", "application/pdf", pdf("Java e Scrum"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.linkedinPdfEm").isNotEmpty())
                .andExpect(jsonPath("$.skills[?(@.nome=='java')].origem").value(org.hamcrest.Matchers.containsInAnyOrder("CURRICULO", "LINKEDIN_PDF")))
                .andExpect(jsonPath("$.skills[?(@.nome=='git')]").exists())
                .andExpect(jsonPath("$.skills[?(@.nome=='scrum')]").exists());
    }

    @Test
    void arquivoQueNaoEPdfEhRejeitado() throws Exception {
        var arq = new MockMultipartFile("arquivo", "cv.pdf", "application/pdf", "isto não é pdf".getBytes());
        mvc.perform(multipart("/api/perfis/DIEGO/curriculo").file(arq)).andExpect(status().isBadRequest());
    }

    @Test
    void salvarUsuarioDoGithubBuscaLinguagensETopics() throws Exception {
        mvc.perform(put("/api/perfis/RAFAEL").contentType(MediaType.APPLICATION_JSON)
                .content("{\"linkedin\":\"https://www.linkedin.com/in/rafa\",\"github\":\"rafa\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.github").value("rafa"))
                .andExpect(jsonPath("$.linkedin").value("https://www.linkedin.com/in/rafa"))
                .andExpect(jsonPath("$.skills[?(@.nome=='python')].origem").value(org.hamcrest.Matchers.contains("GITHUB")))
                .andExpect(jsonPath("$.skills[?(@.nome=='spring')]").exists());
        mvc.perform(put("/api/perfis/RAFAEL").contentType(MediaType.APPLICATION_JSON)
                .content("{\"github\":\"-- inválido\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void falhaDoGithubNaoImpedeSalvarOLink() throws Exception {
        GithubRepos quebrado = u -> { throw new java.io.IOException("sem rede"); };
        var service = new PessoaService(BancoDeTeste.novo(), quebrado);
        var m = MockMvcBuilders.standaloneSetup(new PessoaController(service)).setControllerAdvice(new Erros()).build();
        m.perform(put("/api/perfis/DIEGO").contentType(MediaType.APPLICATION_JSON).content("{\"github\":\"diego\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.github").value("diego"))
                .andExpect(jsonPath("$.skills.length()").value(0));
        assertThat(service.obter(Pessoa.DIEGO).skills()).isEmpty();
    }
}
