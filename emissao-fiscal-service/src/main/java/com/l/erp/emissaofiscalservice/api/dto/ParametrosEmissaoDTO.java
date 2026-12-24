package com.l.erp.emissaofiscalservice.api.dto;

/** Valores gravados na plataforma; {@code null}/vazio = usar o padrão (variável de ambiente) do servidor. */
public record ParametrosEmissaoDTO(String versaoLeiaute, String sefinHomologacao, String sefinProducao,
                                   String ambiente) {

    /** {@code padroes} não tem ambiente: o padrão dele mora no serviço que pede a emissão. */
    public record Response(ParametrosEmissaoDTO valores, ParametrosEmissaoDTO padroes) {
    }

    public record Ambiente(String ambiente) {
    }
}
