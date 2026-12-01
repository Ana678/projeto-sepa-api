package br.ufrn.imd.sepa.monthlyform;

public record ValidationError(String target, String code, String message) {

    public static final String GENERAL = "general";
}
