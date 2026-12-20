package dev.fabrodiego.gapradar.api.pessoa;

import static org.assertj.core.api.Assertions.assertThat;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.ia.ClienteClaude;
import dev.fabrodiego.gapradar.api.pessoa.LeitorCarreira.Carreira;
import dev.fabrodiego.gapradar.api.tech.DicionarioTech;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class LeitorCarreiraTest {

    static final String PDF = """
            Experiência
            Empresa Exemplo
            Desenvolvedor Backend Júnior
            mar 2024 - Presente
            APIs em Java com Spring Boot e PostgreSQL, deploy com Docker.
            Projetos
            Radar de Vagas: coleta de vagas em Java.
            """;

    static final String RESPOSTA = """
            ```json
            {"experiencias":[{"empresa":"Empresa Exemplo","cargo":"Desenvolvedor Backend Júnior",
              "inicio":"mar 2024","fim":"","descricao":"APIs REST.",
              "tecnologias":["Java","Spring","Postgres","Docker","Kubernetes"]}],
             "projetos":[{"nome":"Radar de Vagas","descricao":"Coleta de vagas.","tecnologias":["Java","Kotlin"]},
                         {"nome":"","descricao":"sem nome","tecnologias":[]}]}
            ```
            """;

    DataSource banco;
    PessoaService pessoas;

    @BeforeEach
    void abrir() {
        banco = BancoDeTeste.novo();
        pessoas = new PessoaService(banco, usuario -> null);
    }

    LeitorCarreira leitor(ClienteClaude claude) {
        return new LeitorCarreira(claude, pessoas, new DicionarioTech());
    }

    void guardar(String tipo, String texto) {
        JdbcClient.create(banco).sql("INSERT INTO app.pessoa_texto (pessoa, tipo, texto, atualizado_em) VALUES (?,?,?,?)")
                .params("DIEGO", tipo, texto, 1L).update();
    }

    @Test
    void leExperienciasEProjetosDoPdf() {
        guardar("LINKEDIN_PDF", PDF);
        Carreira c = leitor(ClienteClaude.fixo(RESPOSTA)).ler(Pessoa.DIEGO).orElseThrow();

        assertThat(c.experiencias()).hasSize(1);
        var e = c.experiencias().get(0);
        assertThat(e.empresa()).isEqualTo("Empresa Exemplo");
        assertThat(e.cargo()).isEqualTo("Desenvolvedor Backend Júnior");
        assertThat(e.inicio()).isEqualTo("mar 2024");
        assertThat(e.fim()).isEmpty();
        assertThat(c.projetos()).extracting(LeitorCarreira.Projeto::nome).containsExactly("Radar de Vagas");
    }

    @Test
    void descartaTecnologiaQueOTextoNaoCita() {
        guardar("LINKEDIN_PDF", PDF);
        Carreira c = leitor(ClienteClaude.fixo(RESPOSTA)).ler(Pessoa.DIEGO).orElseThrow();

        assertThat(c.experiencias().get(0).tecnologias())
                .containsExactly("Java", "Spring Boot", "PostgreSQL", "Docker");
        assertThat(c.projetos().get(0).tecnologias()).containsExactly("Java");
    }

    @Test
    void semPdfDoLinkedinUsaOCurriculo() {
        guardar("CURRICULO", PDF);
        assertThat(leitor(ClienteClaude.fixo(RESPOSTA)).ler(Pessoa.DIEGO)).isPresent();
    }

    @Test
    void semTextoGuardadoOuSemIaDevolveVazio() {
        assertThat(leitor(ClienteClaude.fixo(RESPOSTA)).ler(Pessoa.DIEGO)).isEmpty();
        guardar("LINKEDIN_PDF", PDF);
        assertThat(leitor(ClienteClaude.desligado()).ler(Pessoa.DIEGO)).isEmpty();
    }

    @Test
    void respostaForaDoFormatoDevolveVazio() {
        guardar("LINKEDIN_PDF", PDF);
        assertThat(leitor(ClienteClaude.fixo("não consegui ler")).ler(Pessoa.DIEGO)).isEmpty();
        assertThat(leitor(ClienteClaude.fixo("[1,2]")).ler(Pessoa.DIEGO)).isEmpty();
    }
}
