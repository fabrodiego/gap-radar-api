package dev.fabrodiego.gapradar.api.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.VagasDeTeste;
import dev.fabrodiego.gapradar.api.candidatura.CandidaturaService;
import dev.fabrodiego.gapradar.api.candidatura.MatchService;
import dev.fabrodiego.gapradar.api.coletor.ColetorClient;
import dev.fabrodiego.gapradar.api.coletor.ColetorException;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.salario.EstimadorSalario;
import dev.fabrodiego.gapradar.api.vaga.Etapas;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Os endpoints de coleta repassam para o collector (aqui, um fake); a lista e o PATCH leem o banco. */
class ColetorControllerTest {

    static final long PROXIMA = 1_797_490_800_000L;

    static class FakeColetor implements ColetorClient {
        boolean rodando;
        String idImportado;
        boolean semExecucao;
        boolean nuncaRodou;

        @Override
        public Map<String, Object> coletar() {
            if (rodando) {
                throw new ColetorException(409, "Já há uma coleta rodando");
            }
            rodando = true;
            return Map.of("execucaoId", 7);
        }

        @Override
        public Map<String, Object> ultimaExecucao() {
            if (semExecucao) {
                throw new ColetorException(404, "sem execução");
            }
            if (nuncaRodou) {
                return Map.of("rodando", rodando, "proximaEm", PROXIMA);
            }
            return Map.of("id", 7, "novas", 3, "rodando", rodando, "proximaEm", PROXIMA);
        }

        @Override
        public Map<String, Object> importar(String texto, String url) {
            return Map.of("id", idImportado);
        }
    }

    FakeColetor coletor = new FakeColetor();
    MockMvc mvc;
    VagaRepository repo;
    javax.sql.DataSource ds;

    @BeforeEach
    void setUp() {
        ds = BancoDeTeste.novo();
        repo = new VagaRepository(ds);
        var pessoas = new PessoaService(ds, u -> new dev.fabrodiego.gapradar.api.pessoa.GithubRepos.Resumo(
                java.util.List.of(), java.util.List.of()));
        var match = new MatchService(pessoas);
        var cands = new CandidaturaService(ds, repo, pessoas, match);
        var perfis = new dev.fabrodiego.gapradar.api.perfil.PerfilService(
                java.nio.file.Path.of("src/test/resources/perfil-exemplo.yaml"),
                new dev.fabrodiego.gapradar.api.tech.DicionarioTech());
        var controller = new VagaController(repo, coletor, new EstimadorSalario(), perfis,
                new Etapas(repo, e -> {}), match, cands);
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new Erros()).build();
    }

    @Test
    void buscarAgoraRepassaEDevolve202ECom409SeJaRodando() throws Exception {
        mvc.perform(post("/api/coletar")).andExpect(status().isAccepted()).andExpect(jsonPath("$.execucaoId").value(7));
        mvc.perform(post("/api/coleta")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Já há uma coleta rodando"));
    }

    @Test
    void statusRepassaUltimaExecucaoE204SeNuncaRodou() throws Exception {
        mvc.perform(get("/api/coletar/ultima")).andExpect(status().isOk()).andExpect(jsonPath("$.novas").value(3));
        mvc.perform(get("/api/coleta/status")).andExpect(status().isOk());
        mvc.perform(get("/api/versao")).andExpect(jsonPath("$.coletando").value(false));
        coletor.semExecucao = true;
        mvc.perform(get("/api/coleta/status")).andExpect(status().isNoContent());
    }

    @Test
    void statusRepassaAProximaColetaMesmoSemExecucaoAnterior() throws Exception {
        mvc.perform(get("/api/coletar/ultima")).andExpect(jsonPath("$.proximaEm").value(PROXIMA));
        coletor.nuncaRodou = true;
        mvc.perform(get("/api/coletar/ultima")).andExpect(status().isOk())
                .andExpect(jsonPath("$.proximaEm").value(PROXIMA)).andExpect(jsonPath("$.id").doesNotExist());
    }

    @Test
    void colarVagaChamaOCollectorEDevolveAVagaCriada() throws Exception {
        var v = VagasDeTeste.inserir(ds, VagasDeTeste.nova("manual", "Dev Java", "Acme", "", "", "remoto",
                "https://x/1", "Requisitos: Java", Instant.now()));
        coletor.idImportado = v.id();
        mvc.perform(post("/api/vagas/importar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":\"Dev Java na Acme\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Dev Java")).andExpect(jsonPath("$.segmento").value("PROGRAMACAO"));
    }

    @Test
    void listaTrazSegmentoESoAsAbertasPorPadrao() throws Exception {
        VagasDeTeste.inserir(ds, VagasDeTeste.nova("gupy", "Dev A", "E", "", "", "remoto", "https://x/a", "", null));
        VagasDeTeste.inserir(ds, VagasDeTeste.encerrada(VagasDeTeste.comSegmento(
                VagasDeTeste.nova("gupy", "QA B", "E", "", "", "remoto", "https://x/b", "", null), Segmento.QA)));
        mvc.perform(get("/api/vagas")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].segmento").value("PROGRAMACAO")).andExpect(jsonPath("$[0].status").value("NOVA"));
        mvc.perform(get("/api/vagas?encerradas=true")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/vagas?encerradas=true&segmento=QA")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("ENCERRADA"));
    }
}
