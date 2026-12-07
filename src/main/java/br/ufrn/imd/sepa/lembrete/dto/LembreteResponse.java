package br.ufrn.imd.sepa.lembrete.dto;

import java.util.List;

public record LembreteResponse(
        int enviados,
        int ignorados,
        List<String> destinatarios
) {
}
