package br.ufrn.imd.sepa.nadaconsta;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * PDF de uma página só com texto, sem biblioteca: Helvetica com WinAnsiEncoding (cobre os acentos do português).
 * Basta para o Nada Consta; um documento com tabelas ou imagens pediria uma biblioteca de PDF.
 */
final class SimplePdf {

    /** A4 em pontos. */
    private static final float WIDTH = 595;
    private static final float HEIGHT = 842;
    private static final float MARGIN = 72;

    private final StringBuilder content = new StringBuilder();
    private float y = HEIGHT - MARGIN;

    enum Align { LEFT, CENTER }

    SimplePdf text(String text, float size, boolean bold, Align align) {
        for (String line : wrap(text, size, bold)) {
            float x = align == Align.CENTER ? (WIDTH - width(line, size, bold)) / 2 : MARGIN;
            content.append("BT /").append(bold ? "F2" : "F1").append(' ').append(size).append(" Tf ")
                    .append(x).append(' ').append(y).append(" Td (").append(escape(line)).append(") Tj ET\n");
            y -= size * 1.5f;
        }
        return this;
    }

    SimplePdf space(float points) {
        y -= points;
        return this;
    }

    byte[] toBytes() {
        byte[] stream = content.toString().getBytes(StandardCharsets.ISO_8859_1);
        List<String> objects = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %s %s] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>"
                        .formatted((int) WIDTH, (int) HEIGHT),
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        write(out, "%PDF-1.4\n");
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        offsets.add(out.size());
        write(out, "6 0 obj\n<< /Length " + stream.length + " >>\nstream\n");
        out.writeBytes(stream);
        write(out, "\nendstream\nendobj\n");

        int xref = out.size();
        StringBuilder table = new StringBuilder("xref\n0 7\n0000000000 65535 f \n");
        for (int offset : offsets) {
            table.append("%010d 00000 n \n".formatted(offset));
        }
        write(out, table + "trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static List<String> wrap(String text, float size, boolean bold) {
        float max = WIDTH - 2 * MARGIN;
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width(candidate, size, bold) > max) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    /** Largura aproximada (Helvetica): estreitas, largas e o resto pela média. */
    private static float width(String text, float size, boolean bold) {
        float units = 0;
        for (char c : text.toCharArray()) {
            if ("iljtfI.,;:'!|() ".indexOf(c) >= 0) {
                units += 300;
            } else if ("mwMW".indexOf(c) >= 0) {
                units += 850;
            } else if (Character.isUpperCase(c)) {
                units += 680;
            } else {
                units += 556;
            }
        }
        return units * size / 1000 * (bold ? 1.06f : 1f);
    }

    /** Caracteres fora do Latin-1 (ex.: travessão) viram hífen; parênteses e barra são escapados. */
    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') {
                escaped.append('\\').append(c);
            } else if (c > 255) {
                escaped.append(c == '—' || c == '–' ? '-' : '?');
            } else {
                escaped.append(c);
            }
        }
        return escaped.toString();
    }
}
