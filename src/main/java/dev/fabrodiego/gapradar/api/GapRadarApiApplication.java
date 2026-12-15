package dev.fabrodiego.gapradar.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** GapRadar API: perfis, match, candidaturas, dashboard e relatório sobre as vagas coletadas pelo collector. */
@SpringBootApplication
public class GapRadarApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GapRadarApiApplication.class, args);
    }
}
