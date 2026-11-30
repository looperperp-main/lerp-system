package com.l.erp.emissaofiscalservice.api.dto;

import com.l.erp.emissaofiscalservice.domain.DocumentoFiscal;
import com.l.erp.emissaofiscalservice.domain.StatusDocumentoFiscal;

import java.util.UUID;

/**
 * {@code mensagem} traz o motivo da falha quando o documento está em {@code ERRO}; nulo nos demais casos.
 * {@code protocolo} e {@code ultimaMensagemSefaz} (ex.: motivo da rejeição) alimentam o painel "Nota fiscal" do pedido.
 */
public record DocumentoFiscalResponseDTO(
        UUID id,
        String documento,
        String serie,
        long numero,
        StatusDocumentoFiscal status,
        String chaveAcesso,
        String mensagem,
        String protocolo,
        String ultimaMensagemSefaz
) {
    public static DocumentoFiscalResponseDTO from(DocumentoFiscal entidade) {
        return new DocumentoFiscalResponseDTO(
                entidade.getId(),
                entidade.getDocumento(),
                entidade.getSerie(),
                entidade.getNumero(),
                entidade.getStatus(),
                entidade.getChaveAcesso(),
                entidade.getUltimoErro(),
                entidade.getProtocolo(),
                entidade.getUltimaMensagemSefaz());
    }
}
