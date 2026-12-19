package com.l.erp.migracaoservice.util;

import com.l.erp.common.util.Constants;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;

/** Conversão de texto de célula para tipo: usada pela validação agora e pela promoção depois. */
public final class ValorImport {

    // STRICT: no modo padrão (SMART) "31/02/2026" viraria 28/02 em silêncio.
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern(Constants.IMPORT_FORMATO_DATA_BR).withResolverStyle(ResolverStyle.STRICT);

    private ValorImport() {}

    /** Célula em branco vira null (coluna opcional sem valor); o resto vem sem espaços nas pontas. */
    public static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    /** Aceita AAAA-MM-DD (ISO, como o export e o XLSX do SYAX gravam) e DD/MM/AAAA. */
    public static Optional<LocalDate> data(String texto) {
        String t = texto.strip();
        try {
            return Optional.of(t.contains("/") ? LocalDate.parse(t, DATA_BR) : LocalDate.parse(t));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /** SIM/NAO (com ou sem acento), S/N, TRUE/FALSE, 1/0. */
    public static Optional<Boolean> booleano(String texto) {
        String t = texto.strip().toUpperCase(Locale.ROOT).replace("Ã", "A");
        if (Constants.IMPORT_VALORES_VERDADEIRO.contains(t)) return Optional.of(true);
        if (Constants.IMPORT_VALORES_FALSO.contains(t)) return Optional.of(false);
        return Optional.empty();
    }

    /** Aceita vírgula ou ponto decimal; não aceita separador de milhar. */
    public static Optional<BigDecimal> decimal(String texto) {
        try {
            return Optional.of(new BigDecimal(texto.strip().replace(',', '.')));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
