package br.ufrn.imd.sepa.monthlyform;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class ReferenceMonthTest {

    @Test
    void deadlineIsTheFifthOfTheNextMonth() {
        assertThat(ReferenceMonth.deadline(YearMonth.of(2026, 11))).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(ReferenceMonth.deadline(YearMonth.of(2026, 12))).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    void untilTheDeadlineTheCurrentFormIsStillLastMonths() {
        assertThat(ReferenceMonth.current(LocalDate.of(2026, 12, 1))).isEqualTo(YearMonth.of(2026, 11));
        assertThat(ReferenceMonth.current(LocalDate.of(2026, 12, 5))).isEqualTo(YearMonth.of(2026, 11));
        assertThat(ReferenceMonth.current(LocalDate.of(2026, 12, 6))).isEqualTo(YearMonth.of(2026, 12));
        assertThat(ReferenceMonth.current(LocalDate.of(2027, 1, 3))).isEqualTo(YearMonth.of(2026, 12));
    }

    @Test
    void monthBoundsIncludeLeapDay() {
        assertThat(ReferenceMonth.lastDay(YearMonth.of(2028, 2))).isEqualTo(LocalDate.of(2028, 2, 29));
        assertThat(ReferenceMonth.contains(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 1))).isFalse();
    }

    @Test
    void periodOverlapsTheMonthIfItTouchesAnyDay() {
        YearMonth november = YearMonth.of(2026, 11);
        assertThat(ReferenceMonth.overlaps(november, LocalDate.of(2026, 3, 2), null)).isTrue();
        assertThat(ReferenceMonth.overlaps(november, LocalDate.of(2026, 11, 30), null)).isTrue();
        assertThat(ReferenceMonth.overlaps(november, LocalDate.of(2026, 12, 1), null)).isFalse();
        assertThat(ReferenceMonth.overlaps(november, LocalDate.of(2026, 3, 2), LocalDate.of(2026, 11, 1))).isTrue();
        assertThat(ReferenceMonth.overlaps(november, LocalDate.of(2026, 3, 2), LocalDate.of(2026, 10, 31))).isFalse();
    }

    @Test
    void labelIsTheMonthNameInPortuguese() {
        assertThat(ReferenceMonth.label(YearMonth.of(2026, 3))).isEqualTo("março de 2026");
    }

    @Test
    void formatAndParseRoundTrip() {
        assertThat(ReferenceMonth.parse(ReferenceMonth.format(YearMonth.of(2026, 3)))).isEqualTo(YearMonth.of(2026, 3));
        assertThat(ReferenceMonth.format(YearMonth.of(2026, 3))).isEqualTo("2026-03");
    }
}
