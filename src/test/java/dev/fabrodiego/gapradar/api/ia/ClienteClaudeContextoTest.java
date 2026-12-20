package dev.fabrodiego.gapradar.api.ia;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ClienteClaudeContextoTest {

    @Autowired
    ClienteClaude cliente;

    @Test
    void aAplicacaoSobeComOClienteClaude() {
        assertNotNull(cliente);
    }
}
