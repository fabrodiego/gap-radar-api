package dev.fabrodiego.gapradar.api.preparar;

import static org.assertj.core.api.Assertions.assertThat;

import dev.fabrodiego.gapradar.api.BancoDeTeste;
import dev.fabrodiego.gapradar.api.pessoa.Pessoa;
import dev.fabrodiego.gapradar.api.pessoa.PessoaService;
import dev.fabrodiego.gapradar.api.tech.DicionarioTech;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class ChecagemVerdadeTest {

    DataSource banco;
    ChecagemVerdade checagem;

    @BeforeEach
    void abrir() {
        banco = BancoDeTeste.novo();
        checagem = new ChecagemVerdade(new DicionarioTech(), new PessoaService(banco, usuario -> null));
        JdbcClient.create(banco).sql("INSERT INTO app.pessoa_texto (pessoa, tipo, texto, atualizado_em) VALUES (?,?,?,?)")
                .params("DIEGO", "CURRICULO", "Desenvolvedor Java com Spring Boot, PostgreSQL e Docker.", 1L).update();
    }

    @Test
    void textoSoComTecnologiasDoPerfilPassa() {
        String texto = "Trabalhei com Java e Spring Boot, usando Postgres e Docker em produção.";
        assertThat(checagem.foraDoPerfil(texto, Pessoa.DIEGO)).isEmpty();
        assertThat(checagem.aprovar(texto, Pessoa.DIEGO)).contains(texto);
    }

    @Test
    void textoQueCitaTecnologiaForaDoPerfilEDescartado() {
        String texto = "Tenho experiência com Java, Kubernetes e Kotlin.";
        assertThat(checagem.foraDoPerfil(texto, Pessoa.DIEGO)).containsExactlyInAnyOrder("Kubernetes", "Kotlin");
        assertThat(checagem.aprovar(texto, Pessoa.DIEGO)).isEmpty();
    }

    @Test
    void perfilDeOutraPessoaNaoValeParaQuemPediu() {
        // o texto do Diego cita Docker; o Rafael ainda não tem nada guardado
        assertThat(checagem.aprovar("Uso Docker no dia a dia.", Pessoa.RAFAEL)).isEmpty();
    }

    @Test
    void textoSemTecnologiaNenhumaPassa() {
        assertThat(checagem.aprovar("Tenho interesse na vaga e disponibilidade imediata.", Pessoa.RAFAEL)).isPresent();
    }

    @Test
    void skillSoltaNoPerfilUsaONomeCanonico() {
        assertThat(checagem.foraDoPerfil("Banco PostgreSQL e Node.js", List.of("Postgres", "node.js"))).isEmpty();
    }
}
