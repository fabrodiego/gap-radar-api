package dev.fabrodiego.gapradar.api.candidatura;

import dev.fabrodiego.gapradar.api.VagasDeTeste;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.candidatura.Candidatura.Status;
import dev.fabrodiego.gapradar.api.pessoa.GithubRepos;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.pessoa.TipoTexto;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CandidaturaTest {

    javax.sql.DataSource ds;
    PessoaService pessoas;
    VagaRepository vagas;
    MatchService match;
    CandidaturaService service;
    Vaga vaga;

    @BeforeEach
    void setUp() throws Exception {
        ds = BancoDeTeste.novo();
        GithubRepos fake = u -> new GithubRepos.Resumo(java.util.List.of(), java.util.List.of());
        pessoas = new PessoaService(ds, fake);
        vagas = new VagaRepository(ds);
        match = new MatchService(pessoas);
        service = new CandidaturaService(ds, vagas, pessoas, match);
        vaga = VagasDeTeste.nova("gupy", "Desenvolvedor Java Jr", "Acme & Cia", "Palhoça", "SC", "remoto",
                "https://x.gupy.io/job/1", "Java, Spring Boot, Docker e Kubernetes", Instant.now());
        VagasDeTeste.inserir(ds, vaga);
        pessoas.gravarPdf(Pessoa.DIEGO, TipoTexto.CURRICULO, new ByteArrayInputStream(pdf("Java Spring Docker Linux")));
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
    void notaEhAtendeSobreTotal() {
        var d = MatchService.calcular(Pessoa.DIEGO, Set.of("java", "spring", "docker", "kubernetes"),
                Set.of("java", "spring", "docker", "git"));
        assertThat(d.nota()).isEqualTo(75);
        assertThat(d.atende()).containsExactly("docker", "java", "spring");
        assertThat(d.faltam()).containsExactly("kubernetes");
    }

    @Test
    void vagaSemSkillReconhecidaTemNotaZeroEListasVazias() {
        var d = MatchService.calcular(Pessoa.RAFAEL, Set.of(), Set.of("java"));
        assertThat(d.nota()).isZero();
        assertThat(d.atende()).isEmpty();
        assertThat(d.faltam()).isEmpty();
    }

    @Test
    void matchDaVagaUsaAsSkillsDeCadaPerfil() {
        var m = match.detalhe(vaga);
        assertThat(m).extracting(MatchService.Detalhe::pessoa).containsExactlyInAnyOrder(Pessoa.DIEGO, Pessoa.RAFAEL);
        var diego = m.stream().filter(x -> x.pessoa() == Pessoa.DIEGO).findFirst().orElseThrow();
        assertThat(diego.nota()).isEqualTo(75);
        assertThat(diego.faltam()).containsExactly("kubernetes");
        assertThat(m.stream().filter(x -> x.pessoa() == Pessoa.RAFAEL).findFirst().orElseThrow().nota()).isZero();
    }

    @Test
    void cicloIniciarConcluir() {
        assertThat(service.listar(vaga.id())).isEmpty();
        var c = service.iniciar(vaga.id(), Pessoa.DIEGO);
        assertThat(c.status()).isEqualTo(Status.INICIADA);
        assertThat(c.concluidaEm()).isNull();
        assertThat(service.iniciar(vaga.id(), Pessoa.DIEGO).iniciadaEm()).isEqualTo(c.iniciadaEm());
        assertThat(service.concluir(vaga.id(), Pessoa.DIEGO).status()).isEqualTo(Status.CONCLUIDA);
        assertThat(service.listar(vaga.id())).hasSize(1);
        assertThat(service.todas()).containsOnlyKeys(vaga.id());
        assertThatThrownBy(() -> service.concluir(vaga.id(), Pessoa.RAFAEL)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.iniciar("inexistente", Pessoa.RAFAEL)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void pdfEhGeradoNaoVazioEComSkillsDaVagaPrimeiro() throws Exception {
        service.iniciar(vaga.id(), Pessoa.DIEGO);
        byte[] bytes = service.pdf(vaga.id(), Pessoa.DIEGO);
        assertThat(bytes).isNotEmpty();
        assertThat(new String(bytes, 0, 4)).isEqualTo("%PDF");
        try (var doc = Loader.loadPDF(bytes)) {
            String texto = new PDFTextStripper().getText(doc);
            assertThat(texto).contains("Diego", "Desenvolvedor Java Jr", "Acme & Cia");
            assertThat(texto.indexOf("Skills da vaga")).isLessThan(texto.indexOf("Outras skills"));
            assertThat(texto).contains("Experiência");
        }
    }

    @Test
    void dashboardContaMatchGapsCandidaturasEDias() {
        service.iniciar(vaga.id(), Pessoa.DIEGO);
        service.concluir(vaga.id(), Pessoa.DIEGO);
        var d = new DashboardService(vagas, match, service).montar(7);
        assertThat(d.novasPorDia()).hasSize(7);
        assertThat(d.novasPorDia().get(6).total()).isEqualTo(1);
        assertThat(d.vagasPorSegmento()).extracting(DashboardService.SegmentoTotal::total).containsExactly(1L);
        assertThat(d.match().DIEGO()).isEqualTo(1);
        assertThat(d.match().RAFAEL()).isZero();
        assertThat(d.match().AMBOS()).isZero();
        assertThat(d.match().NENHUM()).isZero();
        assertThat(d.topGaps().get(Pessoa.DIEGO)).extracting(DashboardService.Gap::skill).containsExactly("kubernetes");
        assertThat(d.topGaps().get(Pessoa.RAFAEL)).hasSize(4);
        assertThat(d.candidaturas().get(Pessoa.DIEGO)).isEqualTo(new DashboardService.Contagem(1, 1));
        assertThat(d.candidaturas().get(Pessoa.RAFAEL)).isEqualTo(new DashboardService.Contagem(0, 0));
    }

    @Test
    void dashboardRecortaPorSegmentoETrazGapsDeCadaSegmento() {
        var dados = VagasDeTeste.comSegmento(VagasDeTeste.nova("gupy", "Engenheiro de Dados", "Beta", "Palhoça", "SC",
                "remoto", "https://x.gupy.io/job/2", "Python, SQL e Airflow", Instant.now()),
                dev.fabrodiego.gapradar.api.vaga.Segmento.DADOS);
        VagasDeTeste.inserir(ds, dados);
        var todos = new DashboardService(vagas, match, service).montar(7);
        assertThat(todos.segmento()).isNull();
        assertThat(todos.gapsPorSegmento()).containsKeys(dev.fabrodiego.gapradar.api.vaga.Segmento.PROGRAMACAO,
                dev.fabrodiego.gapradar.api.vaga.Segmento.DADOS);
        assertThat(todos.gapsPorSegmento().get(dev.fabrodiego.gapradar.api.vaga.Segmento.PROGRAMACAO)
                .get(Pessoa.DIEGO)).extracting(DashboardService.Gap::skill).containsExactly("kubernetes");

        var soDados = new DashboardService(vagas, match, service).montar(7,
                dev.fabrodiego.gapradar.api.vaga.Segmento.DADOS);
        assertThat(soDados.segmento()).isEqualTo(dev.fabrodiego.gapradar.api.vaga.Segmento.DADOS);
        assertThat(soDados.vagasPorSegmento()).extracting(DashboardService.SegmentoTotal::segmento)
                .containsExactly(dev.fabrodiego.gapradar.api.vaga.Segmento.DADOS);
        assertThat(soDados.topGaps().get(Pessoa.DIEGO)).extracting(DashboardService.Gap::skill)
                .doesNotContain("kubernetes");
        // gaps por segmento não dependem do recorte
        assertThat(soDados.gapsPorSegmento()).isEqualTo(todos.gapsPorSegmento());
    }
}
