package com.l.erp.operacoesservice.repository.vendas;

import com.l.erp.operacoesservice.domain.vendas.PedidoItem;
import com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PedidoItemFiscalSnapshotRepository extends JpaRepository<PedidoItemFiscalSnapshot, UUID> {

    /** Todas as versões dos itens; quem emite fica com a mais recente de cada item (v1 = faturamento, v2+ = recálculo). */
    List<PedidoItemFiscalSnapshot> findAllByPedidoItemIn(List<PedidoItem> itens);
}
