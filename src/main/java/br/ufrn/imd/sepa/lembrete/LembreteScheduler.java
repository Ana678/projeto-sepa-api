package br.ufrn.imd.sepa.lembrete;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LembreteScheduler {

    private final LembreteService service;

    public LembreteScheduler(LembreteService service) {
        this.service = service;
    }

    @Scheduled(cron = "0 0 9 3 * *", zone = "America/Sao_Paulo")
    public void enviarLembretesMensais() {
        service.cobrarAutomaticamente();
    }
}
