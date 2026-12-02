package br.ufrn.imd.sepa.monthlyform;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

public final class ReferenceMonth {

    /** A ficha do mês M vence neste dia do mês M+1. */
    public static final int DEADLINE_DAY = 5;

    /** O supervisor valida a ficha do mês M até este dia do mês M+1. */
    public static final int REVIEW_DEADLINE_DAY = 15;

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private ReferenceMonth() {
    }

    public static LocalDate firstDay(YearMonth month) {
        return month.atDay(1);
    }

    public static LocalDate lastDay(YearMonth month) {
        return month.atEndOfMonth();
    }

    public static boolean contains(YearMonth month, LocalDate date) {
        return YearMonth.from(date).equals(month);
    }

    public static LocalDate deadline(YearMonth month) {
        return month.plusMonths(1).atDay(DEADLINE_DAY);
    }

    public static LocalDate reviewDeadline(YearMonth month) {
        return month.plusMonths(1).atDay(REVIEW_DEADLINE_DAY);
    }

    /** Até o dia do prazo ainda vale o mês anterior (cuja ficha vence agora); depois, o mês atual. */
    public static YearMonth current(LocalDate today) {
        YearMonth thisMonth = YearMonth.from(today);
        return today.getDayOfMonth() <= DEADLINE_DAY ? thisMonth.minusMonths(1) : thisMonth;
    }

    public static String format(YearMonth month) {
        return month.format(FORMAT);
    }

    public static YearMonth parse(String value) {
        return YearMonth.parse(value, FORMAT);
    }
}
