package dev.fabrodiego.gapradar.api.web;

import dev.fabrodiego.gapradar.api.candidatura.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    /** Números dos últimos {@code dias} dias (padrão 30, entre 1 e 365). */
    @GetMapping
    public DashboardService.Dashboard dashboard(@RequestParam(defaultValue = "30") int dias) {
        return dashboard.montar(dias);
    }
}
