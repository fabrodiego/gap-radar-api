package dev.fabrodiego.gapradar.api.candidatura;

import dev.fabrodiego.gapradar.api.candidatura.Candidatura.Status;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.pessoa.TipoTexto;
import dev.fabrodiego.gapradar.api.vaga.Vaga;
import dev.fabrodiego.gapradar.api.vaga.VagaRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Candidatura de uma pessoa a uma vaga (uma por vaga e pessoa), com o PDF ATS gerado ao iniciar. */
@Service
public class CandidaturaService {

    private final JdbcClient jdbc;
    private final VagaRepository vagas;
    private final PessoaService pessoas;
    private final MatchService match;

    public CandidaturaService(DataSource ds, VagaRepository vagas, PessoaService pessoas, MatchService match) {
        this.jdbc = JdbcClient.create(ds);
        this.vagas = vagas;
        this.pessoas = pessoas;
        this.match = match;
    }

    public List<Candidatura> listar(String vagaId) {
        return jdbc.sql("""
                SELECT pessoa, status, iniciada_em, concluida_em FROM app.candidatura WHERE vaga_id=? ORDER BY pessoa""")
                .param(vagaId).query(CandidaturaService::mapear).list();
    }

    /** Todas de uma vez, por id da vaga (para a lista de vagas, sem uma consulta por vaga). */
    public Map<String, List<Candidatura>> todas() {
        Map<String, List<Candidatura>> out = new HashMap<>();
        jdbc.sql("SELECT vaga_id, pessoa, status, iniciada_em, concluida_em FROM app.candidatura ORDER BY pessoa")
                .query((rs, i) -> {
                    out.computeIfAbsent(rs.getString("vaga_id"), k -> new java.util.ArrayList<>())
                            .add(mapear(rs, i));
                    return 0;
                }).list();
        return out;
    }

    /** Cria a candidatura e o PDF; se já existe, devolve a que existe. */
    public Candidatura iniciar(String vagaId, Pessoa p) {
        Optional<Candidatura> atual = buscar(vagaId, p);
        if (atual.isPresent()) {
            return atual.get();
        }
        Vaga vaga = vagas.buscar(vagaId).orElseThrow(() -> new NoSuchElementException("Vaga não encontrada"));
        byte[] pdf = CurriculoPdf.gerar(pessoas.obter(p), pessoas.texto(p, TipoTexto.CURRICULO).orElse(null), vaga,
                match.requisitos(vaga));
        jdbc.sql("""
                INSERT INTO app.candidatura (vaga_id, pessoa, status, iniciada_em, pdf) VALUES (?,?,?,?,?)
                ON CONFLICT DO NOTHING""")
                .params(vagaId, p.name(), Status.INICIADA.name(), Instant.now().toEpochMilli(), pdf).update();
        return buscar(vagaId, p).orElseThrow();
    }

    public Candidatura concluir(String vagaId, Pessoa p) {
        buscar(vagaId, p).orElseThrow(() -> new NoSuchElementException("Candidatura não iniciada"));
        jdbc.sql("UPDATE app.candidatura SET status=?, concluida_em=COALESCE(concluida_em, ?) WHERE vaga_id=? AND pessoa=?")
                .params(Status.CONCLUIDA.name(), Instant.now().toEpochMilli(), vagaId, p.name()).update();
        return buscar(vagaId, p).orElseThrow();
    }

    public byte[] pdf(String vagaId, Pessoa p) {
        return jdbc.sql("SELECT pdf FROM app.candidatura WHERE vaga_id=? AND pessoa=?").params(vagaId, p.name())
                .query((rs, i) -> rs.getBytes("pdf")).optional()
                .orElseThrow(() -> new NoSuchElementException("Candidatura não iniciada"));
    }

    private Optional<Candidatura> buscar(String vagaId, Pessoa p) {
        return jdbc.sql("""
                SELECT pessoa, status, iniciada_em, concluida_em FROM app.candidatura WHERE vaga_id=? AND pessoa=?""")
                .params(vagaId, p.name()).query(CandidaturaService::mapear).optional();
    }

    private static Candidatura mapear(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        long fim = rs.getLong("concluida_em");
        boolean semFim = rs.wasNull();
        return new Candidatura(Pessoa.valueOf(rs.getString("pessoa")), Status.valueOf(rs.getString("status")),
                Instant.ofEpochMilli(rs.getLong("iniciada_em")), semFim ? null : Instant.ofEpochMilli(fim));
    }
}
