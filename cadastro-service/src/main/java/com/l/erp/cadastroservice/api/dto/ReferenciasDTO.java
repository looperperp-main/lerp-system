package com.l.erp.cadastroservice.api.dto;

import java.util.List;
import java.util.UUID;

/** Contrato de {@code POST /api/v1/interno/referencias/validar}. Id ausente na resposta = não existe no tenant. */
public final class ReferenciasDTO {

    private ReferenciasDTO() {}

    public record Request(List<UUID> clienteIds, List<UUID> produtoIds) {
        public Request {
            clienteIds = clienteIds == null ? List.of() : clienteIds;
            produtoIds = produtoIds == null ? List.of() : produtoIds;
        }
    }

    public record Response(List<ClienteRef> clientes, List<ProdutoRef> produtos) {}

    public record ClienteRef(UUID id, Boolean ativo) {}

    public record ProdutoRef(UUID id, Boolean ativo, String tipo, String nome) {}
}
