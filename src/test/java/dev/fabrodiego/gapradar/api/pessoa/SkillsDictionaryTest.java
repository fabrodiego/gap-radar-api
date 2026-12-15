package dev.fabrodiego.gapradar.api.pessoa;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SkillsDictionaryTest {

    @Test
    void temCercaDeOitentaSkills() {
        assertThat(SkillsDictionary.tamanho()).isBetween(75, 130);
    }

    @Test
    void achaSkillsESinonimosNormalizados() {
        var s = SkillsDictionary.extrair("Java 17, Spring Boot, PostgreSQL, K8s e Power BI. Experiência com Integração Contínua");
        assertThat(s).contains("java", "spring", "postgres", "kubernetes", "power bi", "ci/cd");
    }

    @Test
    void javaNaoCasaComJavascriptNemCComCsharp() {
        assertThat(SkillsDictionary.extrair("JavaScript e TypeScript")).containsExactlyInAnyOrder("javascript", "typescript");
        assertThat(SkillsDictionary.extrair("C# e .NET")).containsExactlyInAnyOrder("c#", ".net");
    }

    @Test
    void topicsDoGithubComHifenCasam() {
        assertThat(SkillsDictionary.extrair("spring-boot\ndocker\nreact")).containsExactlyInAnyOrder("spring", "docker", "react");
    }

    @Test
    void textoVazioOuSemSkill() {
        assertThat(SkillsDictionary.extrair(null)).isEmpty();
        assertThat(SkillsDictionary.extrair("Gosto de cozinhar")).isEmpty();
    }
}
