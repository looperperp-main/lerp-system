package com.l.erp.operacoesservice.services.vendas;

import com.l.erp.operacoesservice.domain.vendas.Pedido;

/**
 * Pede o registro em {@code audit.events} de uma operação do pedido que não tem evento de negócio próprio
 * (recálculo do snapshot fiscal, reenvio de nota). Publicado dentro da transação e consumido só depois do commit
 * pelo {@code PedidoEventListener} — nada vai pra auditoria se a operação der rollback.
 */
public record PedidoAuditoriaEvent(String acao, Pedido pedido) {
}
