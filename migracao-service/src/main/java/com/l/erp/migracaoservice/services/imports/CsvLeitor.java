package com.l.erp.migracaoservice.services.imports;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.migracaoservice.util.ValorExport;
import org.springframework.http.HttpStatus;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * CSV RFC 4180 em UTF-8 (com ou sem BOM). O separador é detectado no cabeçalho: o Excel em
 * português salva com ';', o export do SYAX usa ','. Aspas duplas protegem separador e quebra de linha.
 */
public class CsvLeitor implements LeitorTabular {

    private static final int LIMITE_CABECALHO = 65_536;

    @Override
    public void ler(Path arquivo, ConsumidorLinha consumidor) throws IOException {
        try (BufferedReader in = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
            in.mark(1);
            if (in.read() != '﻿') in.reset();
            char separador = detectarSeparador(in);

            List<String> campos = new ArrayList<>();
            StringBuilder atual = new StringBuilder();
            boolean emAspas = false;
            int numero = 0;
            int lido;
            while ((lido = in.read()) != -1) {
                char c = (char) lido;
                if (emAspas) {
                    if (c != '"') {
                        atual.append(c);
                        limitar(atual);             // o `continue` pula o teste do fim do laço: aspas que nunca fecham passavam
                        continue;
                    }
                    in.mark(1);
                    int proximo = in.read();
                    if (proximo == '"') {
                        atual.append('"');          // "" dentro de aspas = aspas literal
                    } else {
                        emAspas = false;
                        if (proximo != -1) in.reset();
                    }
                } else if (c == '"' && atual.isEmpty()) {
                    emAspas = true;                 // aspas só abrem no início do campo
                } else if (c == separador) {
                    campos.add(ValorExport.restaurarFormula(atual.toString()));
                    atual.setLength(0);
                } else if (c == '\n') {
                    campos.add(ValorExport.restaurarFormula(atual.toString()));
                    atual.setLength(0);
                    consumidor.aceitar(++numero, new ArrayList<>(campos));
                    campos.clear();
                } else if (c != '\r') {
                    atual.append(c);
                }
                limitar(atual);
            }
            if (!atual.isEmpty() || !campos.isEmpty()) {    // última linha sem quebra final
                campos.add(ValorExport.restaurarFormula(atual.toString()));
                consumidor.aceitar(++numero, campos);
            }
        }
    }

    /** Campo acima do limite do Excel (32.767) é arquivo fora do modelo: 422, sem deixar o campo engolir o arquivo na memória. */
    private static void limitar(StringBuilder campo) {
        if (campo.length() > Constants.IMPORT_CAMPO_MAX_CHARS) {
            throw new BusinessException(Constants.IMPORT_CAMPO_GRANDE, HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    /** Olha só a primeira linha e volta o leitor ao início: o cabeçalho nunca tem aspas nem o separador no nome. */
    private static char detectarSeparador(BufferedReader in) throws IOException {
        in.mark(LIMITE_CABECALHO);
        int virgulas = 0;
        int pontoVirgulas = 0;
        int c;
        while ((c = in.read()) != -1 && c != '\n') {
            if (c == ',') virgulas++;
            if (c == ';') pontoVirgulas++;
        }
        in.reset();
        return pontoVirgulas > virgulas ? ';' : ',';
    }
}
