package com.l.erp.operacoesservice.infra.kafka;

import com.l.erp.common.util.Constants;
import com.l.erp.operacoesservice.domain.vendas.Pedido;
import com.l.erp.operacoesservice.services.vendas.PedidoAuditoriaEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PedidoEventListenerTest {

    @Mock
    private PedidoEventProducer producer;

    @Test
    void aoAuditar_delegaAcaoEPedidoAoProducer() {
        Pedido pedido = Pedido.builder().id(UUID.randomUUID()).build();

        new PedidoEventListener(producer).aoAuditar(
                new PedidoAuditoriaEvent(Constants.AUDIT_ACAO_PEDIDO_SNAPSHOT_FISCAL_RECALCULADO, pedido));

        verify(producer).auditar(Constants.AUDIT_ACAO_PEDIDO_SNAPSHOT_FISCAL_RECALCULADO, pedido);
    }
}
