package dev.gutubir.radar.coleta;

import dev.gutubir.radar.vaga.VagaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * A cada 8 horas (0h, 8h e 16h) com o app no ar, confere as vagas que saíram do ar e coleta as novas, e ao subir o app se ainda não coletou hoje. Depois confere
 * quais vagas saíram do ar.
 */
@Component
public class ColetaAgendada {

    static final String CRON = "0 0 0/8 * * *";

    private static final Logger log = LoggerFactory.getLogger(ColetaAgendada.class);
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final ColetaService coleta;
    private final VagaRepository repo;
    private final boolean aoAbrirLigado;
    private final VagasEncerradas encerradas;

    public ColetaAgendada(ColetaService coleta, VagaRepository repo,
            VagasEncerradas encerradas,
            @org.springframework.beans.factory.annotation.Value("${radar.coleta-ao-abrir:true}") boolean aoAbrirLigado) {
        this.coleta = coleta;
        this.repo = repo;
        this.aoAbrirLigado = aoAbrirLigado;
        this.encerradas = encerradas;
    }

    @Scheduled(cron = CRON, zone = "America/Sao_Paulo")
    public void diaria() {
        int fechadas = encerradas.conferir();
        int verificadas = encerradas.ultimasVerificadas();
        ResultadoColeta r = coleta.coletar();
        log.info("Ciclo: {} verificadas, {} fechadas, {} novas", verificadas, fechadas, r == null ? 0 : r.novas());
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void aoAbrir() {
        if (!aoAbrirLigado) {
            return;
        }
        Instant inicioDoDia = LocalDate.now(FUSO).atStartOfDay(FUSO).toInstant();
        if (repo.coletadasEntre(inicioDoDia, Instant.now().plusSeconds(60)).isEmpty()) {
            coleta.coletar();
        }
        encerradas.conferir();
    }
}
