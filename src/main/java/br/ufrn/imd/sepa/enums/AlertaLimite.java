package br.ufrn.imd.sepa.enums;

/** Onde o caso está em relação ao limite de 1 ano de atendimento, prorrogável por mais 1 (UC07). */
public enum AlertaLimite {
    SEM_ATENDIMENTO,
    NO_PRAZO,
    PERTO_DE_1_ANO,
    PASSOU_DE_1_ANO,
    EM_PRORROGACAO,
    PASSOU_DE_2_ANOS,
    ENCERRADO
}
