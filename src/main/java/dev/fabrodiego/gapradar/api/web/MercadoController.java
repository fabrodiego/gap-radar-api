package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.mercado.MercadoService;
import dev.fabrodiego.gapradar.api.vaga.Segmento;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mercado")
public class MercadoController {

    private final MercadoService mercado;

    public MercadoController(MercadoService mercado) {
        this.mercado = mercado;
    }

    /**
     * Skills mais pedidas mês a mês nos últimos {@code meses} (padrão 6, até 24), do histórico de requisitos que fica
     * guardado mesmo com a vaga encerrada. {@code segmento} filtra a série; {@code porSegmento} traz sempre todos.
     */
    @GetMapping("/tendencia")
    public MercadoService.Tendencia tendencia(@RequestParam(defaultValue = "6") int meses,
            @RequestParam(required = false) Segmento segmento, @RequestParam(defaultValue = "10") int top) {
        return mercado.tendencia(meses, segmento, top);
    }
}
