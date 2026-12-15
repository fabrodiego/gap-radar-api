package dev.gutubir.radar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Radar de Vagas: coleta vagas de TI, classifica pelo perfil e serve a tela em http://localhost:8080. */
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class RadarApplication {

    public static void main(String[] args) {
        SpringApplication.run(RadarApplication.class, args);
    }
}
