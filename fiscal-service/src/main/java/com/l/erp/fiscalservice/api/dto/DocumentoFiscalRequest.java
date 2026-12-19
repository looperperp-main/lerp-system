package com.l.erp.fiscalservice.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * Documento fiscal completo: itens + valores de cabeçalho a ratear (frete, seguro, outras despesas
 * e desconto incondicional). Os itens já carregam UF, município, regime e competência.
 * Componente informado no cabeçalho NÃO pode vir também no item (400 — duplicaria o valor).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentoFiscalRequest {

    @Valid
    @NotEmpty
    private List<MotorFiscalRequest> itens;

    @PositiveOrZero
    private BigDecimal valorFrete;
    @PositiveOrZero
    private BigDecimal valorSeguro;
    @PositiveOrZero
    private BigDecimal valorOutrasDespesas;
    @PositiveOrZero
    private BigDecimal valorDesconto; // apenas INCONDICIONAL
}
