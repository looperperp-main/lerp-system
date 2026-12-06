package com.l.erp.operacoesservice.api.dto;

import java.util.UUID;

/**
 * Corpo opcional de {@code POST /pedidos/{id}/faturar}. {@code estabelecimentoId} escolhe a matriz ou a filial
 * que emite a nota; sem ele vale o estabelecimento do depósito da expedição e, não havendo, o próprio.
 */
public record FaturarPedidoRequestDTO(UUID estabelecimentoId) {
}
