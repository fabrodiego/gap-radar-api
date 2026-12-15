package dev.fabrodiego.gapradar.api.vaga;

import static org.assertj.core.api.Assertions.assertThat;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.VagasDeTeste;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VagaRepositoryTest {

    DataSource ds;
    VagaRepository repo;

    @BeforeEach
    void setUp() {
        ds = BancoDeTeste.novo();
        repo = new VagaRepository(ds);
    }

    Vaga vaga(String titulo, String url, Segmento segmento, boolean aberta) {
        Vaga v = VagasDeTeste.comSegmento(VagasDeTeste.nova("gupy", titulo, "Empresa X", "Palhoça", "SC", "hibrido", url,
                "Requisitos: Java", Instant.parse("2026-11-20T10:00:00Z")), segmento);
        return VagasDeTeste.inserir(ds, aberta ? v : VagasDeTeste.encerrada(v));
    }

    @Test
    void semLinhaDeSituacaoAVagaEhNovaELeOSegmentoDaColeta() {
        Vaga v = vaga("Analista de QA", "https://x/1", Segmento.QA, true);
        Vaga lida = repo.buscar(v.id()).orElseThrow();
        assertThat(lida.status()).isEqualTo(Status.NOVA);
        assertThat(lida.segmento()).isEqualTo(Segmento.QA);
        assertThat(lida.aberta()).isTrue();
        assertThat(lida.publicadaEm()).isEqualTo(Instant.parse("2026-11-20T10:00:00Z"));
    }

    @Test
    void definirStatusGravaEmVagaSituacaoETrocaDepois() {
        Vaga v = vaga("Dev Java", "https://x/2", Segmento.PROGRAMACAO, true);
        repo.definirStatus(v.id(), Status.PREPARADA);
        repo.definirStatus(v.id(), Status.CANDIDATADO);
        assertThat(repo.buscar(v.id()).orElseThrow().status()).isEqualTo(Status.CANDIDATADO);
    }

    @Test
    void feedMostraSoAbertasEPedirEncerradasTrazTodas() {
        vaga("Dev Aberta", "https://x/3", Segmento.PROGRAMACAO, true);
        Vaga fechada = vaga("Dev Fechada", "https://x/4", Segmento.PROGRAMACAO, false);
        assertThat(repo.listarFeed(null, false)).extracting(Vaga::titulo).containsExactly("Dev Aberta");
        assertThat(repo.listarFeed(null, true)).hasSize(2);
        assertThat(repo.buscar(fechada.id()).orElseThrow().status()).isEqualTo(Status.ENCERRADA);
    }

    @Test
    void vagaEncerradaContinuaNoFeedSeJaTeveCandidatura() {
        Vaga v = vaga("Dev Candidatada", "https://x/5", Segmento.PROGRAMACAO, false);
        repo.definirStatus(v.id(), Status.ENTREVISTA);
        assertThat(repo.listarFeed(null, false)).extracting(Vaga::id).containsExactly(v.id());
    }

    @Test
    void filtroPorSegmentoEContagemSoDasAbertas() {
        vaga("Dev", "https://x/6", Segmento.PROGRAMACAO, true);
        vaga("QA", "https://x/7", Segmento.QA, true);
        vaga("QA velha", "https://x/8", Segmento.QA, false);
        assertThat(repo.listarFeed(Segmento.QA, false)).extracting(Vaga::titulo).containsExactly("QA");
        var c = repo.contarPorSegmento();
        assertThat(c.get(Segmento.PROGRAMACAO)).isEqualTo(1);
        assertThat(c.get(Segmento.QA)).isEqualTo(1);
        assertThat(c.get(Segmento.INFRA)).isZero();
    }

    @Test
    void coletadasEntreFiltraPorData() {
        vaga("Dev", "https://x/9", Segmento.PROGRAMACAO, true);
        assertThat(repo.coletadasEntre(Instant.now().minusSeconds(60), Instant.now().plusSeconds(60))).hasSize(1);
        assertThat(repo.coletadasEntre(Instant.parse("2020-01-01T00:00:00Z"), Instant.parse("2020-01-02T00:00:00Z")))
                .isEmpty();
    }

    @Test
    void etapasERegistroDeMudanca() {
        Vaga v = vaga("Dev", "https://x/10", Segmento.PROGRAMACAO, true);
        repo.registrarEtapa(v.id(), Status.CANDIDATADO, Instant.now());
        assertThat(repo.etapas(v.id())).extracting(VagaRepository.Etapa::status).containsExactly(Status.CANDIDATADO);
        assertThat(repo.ultimaMudancaDeEtapa()).containsKey(v.id());
        assertThat(repo.versao()).isNotBlank();
    }
}
