package br.ufrn.imd.sepa.monthlyform;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufrn.imd.sepa.enums.ModalidadeTipo;
import br.ufrn.imd.sepa.enums.SituacaoMes;
import br.ufrn.imd.sepa.enums.StatusProntuario;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MonthlyFormValidatorTest {

    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);
    private static final UUID USER = UUID.randomUUID();

    private static LocalDate nov(int day) {
        return LocalDate.of(2026, 11, day);
    }

    private static MonthlyFormDraft.Row row(String id, UUID user, ModalidadeTipo modality, SituacaoMes status, String note, LocalDate... dates) {
        return new MonthlyFormDraft.Row(id, user, modality, status, note, List.of(dates));
    }

    private static MonthlyFormDraft form(MonthlyFormDraft.Row... rows) {
        return new MonthlyFormDraft(NOVEMBER, false, null, List.of(rows));
    }

    private static List<String> codes(MonthlyFormDraft form) {
        return MonthlyFormValidator.validate(form).stream().map(ValidationError::code).toList();
    }

    @Test
    void validFormHasNoErrors() {
        assertThat(codes(form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(3), nov(10))))).isEmpty();
    }

    @Test
    void emptyFormAsksForRowsOrNoSessions() {
        assertThat(MonthlyFormValidator.validate(form())).extracting(ValidationError::target, ValidationError::code)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(ValidationError.GENERAL, "NO_ROWS"));
    }

    @Test
    void noSessionsNeedsAReasonAndIgnoresRows() {
        assertThat(codes(new MonthlyFormDraft(NOVEMBER, true, "  ", List.of()))).containsExactly("NO_SESSIONS_REASON_REQUIRED");
        assertThat(codes(new MonthlyFormDraft(NOVEMBER, true, "Férias", List.of()))).isEmpty();
    }

    @Test
    void repeatedDateIsReportedOnce() {
        var errors = MonthlyFormValidator.validate(form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null,
                nov(3), nov(3), nov(3))));
        assertThat(errors).extracting(ValidationError::code).containsExactly("DUPLICATE_DATE");
        assertThat(errors.getFirst().target()).isEqualTo("r1");
        assertThat(errors.getFirst().message()).isEqualTo("Data repetida: 03/11.");
    }

    @Test
    void dateOutsideTheMonth() {
        assertThat(codes(form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(30),
                LocalDate.of(2026, 12, 1))))).containsExactly("DATE_OUTSIDE_MONTH");
    }

    @Test
    void rowWithoutDatesOrUser() {
        assertThat(codes(form(row("r1", null, ModalidadeTipo.GRUPO, SituacaoMes.SEGUE_EM_ATENDIMENTO, null))))
                .containsExactly("SERVICE_USER_REQUIRED", "DATES_REQUIRED");
    }

    @Test
    void referralNeedsWhere() {
        assertThat(codes(form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.ENCAMINHADO, " ", nov(3)))))
                .containsExactly("REFERRAL_NOTE_REQUIRED");
        assertThat(codes(form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.ENCAMINHADO, "CAPS", nov(3))))).isEmpty();
    }

    @Test
    void sameUserTwiceInTheSameModality() {
        assertThat(codes(form(
                row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(3)),
                row("r2", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(4)),
                row("r3", USER, ModalidadeTipo.GRUPO, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(5)))))
                .containsExactly("DUPLICATE_SERVICE_USER");
    }

    @Test
    void sessionRecordRuleOnlyWhenEnabled() {
        MonthlyFormDraft draft = form(row("r1", USER, ModalidadeTipo.PSICOTERAPIA, SituacaoMes.SEGUE_EM_ATENDIMENTO, null, nov(3), nov(10)));
        MonthlyFormValidator.SessionRecordLookup records = (user, date) ->
                date.equals(nov(3)) ? Optional.of(StatusProntuario.RASCUNHO) : Optional.empty();

        assertThat(MonthlyFormValidator.validate(draft, false, records)).isEmpty();
        assertThat(MonthlyFormValidator.validate(draft, true, records)).extracting(ValidationError::code)
                .containsExactly("SESSION_RECORD_MISSING", "SESSION_RECORD_DRAFT");
    }
}
