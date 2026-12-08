package br.ufrn.imd.sepa.activity;

import br.ufrn.imd.sepa.activity.dto.Activity;
import br.ufrn.imd.sepa.activity.dto.ActivityOptions;
import br.ufrn.imd.sepa.activity.dto.ActivityRequest;
import br.ufrn.imd.sepa.enums.Perfil;
import br.ufrn.imd.sepa.sessao.PerfisPermitidos;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Atividades coletivas registradas pelo Setor de Registro (UC08). */
@RestController
@RequestMapping("/api/activities")
@PerfisPermitidos(Perfil.REGISTRO)
public class ActivityController {

    private final ActivityService service;

    public ActivityController(ActivityService service) {
        this.service = service;
    }

    @GetMapping
    public List<Activity> list(@RequestParam(required = false) LocalDate start,
            @RequestParam(required = false) LocalDate end) {
        return service.list(start, end);
    }

    @GetMapping("/options")
    public ActivityOptions options() {
        return service.options();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Activity create(@Valid @RequestBody ActivityRequest request) {
        return service.create(request);
    }
}
