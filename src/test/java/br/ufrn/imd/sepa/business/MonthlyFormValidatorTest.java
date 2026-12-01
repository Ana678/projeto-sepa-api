package br.ufrn.imd.sepa.business;

import br.ufrn.imd.sepa.entity.FichaMensal;
import br.ufrn.imd.sepa.entity.LinhaFicha;
import br.ufrn.imd.sepa.entity.Modalidade;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.SessaoFicha;
import br.ufrn.imd.sepa.entity.UsuarioAtendido;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import br.ufrn.imd.sepa.enums.VinculoUFRN;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MonthlyFormValidatorTest {

    private final MonthlyFormValidator validator = new MonthlyFormValidator();

    @Test
    void rejectsDuplicateDatesInTheSameLine() {
        FichaMensal form = baseForm();
        LinhaFicha line = baseLine();
        line.setSessoes(List.of(session("2026-11-10"), session("2026-11-10")));
        form.setLinhas(List.of(line));

        MonthlyFormValidationResult result = validator.validate(form, LocalDate.parse("2026-12-05"));

        assertFalse(result.isValid());
        assertTrue(result.errors().contains("lines[0].sessions.date.duplicated"));
    }

    @Test
    void rejectsFormWithoutRequiredFields() {
        MonthlyFormValidationResult result = validator.validate(new FichaMensal(), LocalDate.parse("2026-12-05"));

        assertFalse(result.isValid());
        assertTrue(result.errors().contains("form.reference.required"));
        assertTrue(result.errors().contains("form.link.required"));
    }

    @Test
    void acceptsSubmissionOnTheFifthDayOfTheFollowingMonth() {
        FichaMensal form = baseForm();
        form.setJustificativaSemAtendimento("No appointments during the month.");

        assertTrue(validator.validate(form, LocalDate.parse("2026-12-05")).isValid());
    }

    private FichaMensal baseForm() {
        FichaMensal form = new FichaMensal();
        form.setReferencia(LocalDate.parse("2026-11-01"));
        form.setVinculo(baseLink());
        return form;
    }

    private LinhaFicha baseLine() {
        LinhaFicha line = new LinhaFicha();
        UsuarioAtendido user = new UsuarioAtendido();
        user.setPessoa(person("User"));
        user.setVinculoUFRN(VinculoUFRN.NAO_IDENTIFICADO);
        Modalidade modality = new Modalidade();
        modality.setTipo(ModalidadeTipo.OUTRA);
        line.setUsuario(user);
        line.setModalidade(modality);
        line.setSituacao(SituacaoMes.SEGUE_EM_ATENDIMENTO);
        return line;
    }

    private SessaoFicha session(String date) {
        SessaoFicha session = new SessaoFicha();
        session.setData(LocalDate.parse(date));
        return session;
    }

    private Vinculo baseLink() {
        Vinculo link = new Vinculo();
        link.setPessoa(person("Scholar"));
        link.setTipo(TipoVinculo.EXTENSAO);
        link.setDataInicio(LocalDate.parse("2026-01-01"));
        return link;
    }

    private Pessoa person(String name) {
        Pessoa person = new Pessoa();
        person.setNome(name);
        return person;
    }
}
