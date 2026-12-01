package br.ufrn.imd.sepa.business;

import br.ufrn.imd.sepa.entity.ExcecaoSupervisor;
import br.ufrn.imd.sepa.entity.Pessoa;
import br.ufrn.imd.sepa.entity.Vinculo;
import br.ufrn.imd.sepa.enums.TipoVinculo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PermissionRuleTest {

    private final PermissionRule rule = new PermissionRule();
    private final LocalDate evaluationDate = LocalDate.parse("2026-12-01");

    @Test
    void expiredExceptionDoesNotAllowPersonWithPendingIssue() {
        Pessoa person = person("Scholar");
        ExcecaoSupervisor exception = new ExcecaoSupervisor();
        exception.setPessoa(person);
        exception.setValidaAte(evaluationDate.minusDays(1));

        PermissionResult result = rule.evaluate(
                person, List.of(link(person)), true, null, null, List.of(exception), evaluationDate);

        assertFalse(result.allowed());
        assertEquals(List.of("permission.pendingIssue"), result.reasons());
    }

    @Test
    void validExceptionAllowsPersonWithPendingIssue() {
        Pessoa person = person("Scholar");
        ExcecaoSupervisor exception = new ExcecaoSupervisor();
        exception.setPessoa(person);
        exception.setValidaAte(evaluationDate);

        PermissionResult result = rule.evaluate(
                person, List.of(link(person)), true, null, null, List.of(exception), evaluationDate);

        assertTrue(result.allowed());
    }

    @Test
    void blocksPersonAfterTheFifteenDayDeadline() {
        Pessoa person = person("Scholar");
        LocalDate withdrawalDate = evaluationDate.minusDays(16);

        PermissionResult result = rule.evaluate(
                person, List.of(link(person)), false, withdrawalDate, null, List.of(), evaluationDate);

        assertFalse(result.allowed());
        assertEquals(List.of("permission.regularization.deadlineExceeded"), result.reasons());
    }

    @Test
    void appliesPendingIssueToPersonWithMultipleLinks() {
        Pessoa person = person("Scholar");

        PermissionResult result = rule.evaluate(
                person,
                List.of(link(person), link(person)),
                true,
                null,
                null,
                List.of(),
                evaluationDate);

        assertFalse(result.allowed());
        assertEquals(List.of("permission.pendingIssue"), result.reasons());
    }

    private Vinculo link(Pessoa person) {
        Vinculo link = new Vinculo();
        link.setPessoa(person);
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
