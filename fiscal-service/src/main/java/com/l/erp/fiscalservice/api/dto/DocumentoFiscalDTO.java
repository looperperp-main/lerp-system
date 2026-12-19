package com.l.erp.fiscalservice.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado do cálculo de um documento: itens (na ordem da entrada) e totais. Os totais de tributo
 * são a soma dos itens, como o grupo total da NF-e — não há resíduo de tributo a distribuir, o
 * resíduo de centavos é do RATEIO do cabeçalho (feito antes do cálculo).
 */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DocumentoFiscalDTO(
        List<OperacaoFiscalDTO> itens,
        BigDecimal baseCalculo,
        BigDecimal valorIs,
        BigDecimal valorIbs,
        BigDecimal valorCbs,
        BigDecimal valorIcms,
        BigDecimal valorIss,
        BigDecimal valorPis,
        BigDecimal valorCofins) {
}
