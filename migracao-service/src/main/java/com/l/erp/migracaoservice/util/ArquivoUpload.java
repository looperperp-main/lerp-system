package com.l.erp.migracaoservice.util;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Passos de upload comuns ao import self-service e ao concierge: gravar no disco, nome seguro e extensão aceita. */
public final class ArquivoUpload {

    private ArquivoUpload() {}

    public static void gravar(MultipartFile arquivo, Path destino) {
        try {
            Files.createDirectories(destino.getParent());
            arquivo.transferTo(destino);
        } catch (IOException e) {
            throw new UncheckedIOException(e);     // disco: falha nossa, vira 500 no handler global
        }
    }

    /** Navegadores antigos mandam o caminho completo; fica só o último segmento, limitado ao tamanho da coluna. */
    public static String nomeSeguro(String original) {
        String nome = original == null ? "" : original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1).strip();
        return nome.length() > Constants.IMPORT_NOME_ARQUIVO_MAX ? nome.substring(nome.length() - Constants.IMPORT_NOME_ARQUIVO_MAX) : nome;
    }

    /** Extensão em minúsculas, ou "" se não houver. */
    public static String extensao(String nome) {
        int ponto = nome.lastIndexOf('.');
        return ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
    }

    /** Extensão de arquivo no modelo do SYAX (xlsx ou csv); qualquer outra é 400. */
    public static String extensaoModelo(String nome) {
        String ext = extensao(nome);
        if (!ext.equals(Constants.IMPORT_EXTENSAO_XLSX) && !ext.equals(Constants.IMPORT_EXTENSAO_CSV)) {
            throw new BusinessException(Constants.IMPORT_FORMATO_INVALIDO, HttpStatus.BAD_REQUEST);
        }
        return ext;
    }
}
