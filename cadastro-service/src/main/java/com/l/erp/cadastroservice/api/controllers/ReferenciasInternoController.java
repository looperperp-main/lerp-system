package com.l.erp.cadastroservice.api.controllers;

import com.l.erp.cadastroservice.api.dto.ReferenciasDTO;
import com.l.erp.cadastroservice.repository.ClienteRepository;
import com.l.erp.cadastroservice.repository.ProdutoRepository;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.l.erp.cadastroservice.util.SecurityUtils.getCurrentTenantId;

/**
 * Validação em lote de referências para o operacoes-service (spec o2c-vendas §2/§7). Somente leitura, sem
 * {@code @PreAuthorize} (protegido pelo InternalRequestFilter), mesmo padrão de ProdutoFornecedorInternoController.
 */
@RestController
@RequestMapping("/api/v1/interno/referencias")
public class ReferenciasInternoController {

    private final ClienteRepository clienteRepository;
    private final ProdutoRepository produtoRepository;

    public ReferenciasInternoController(ClienteRepository clienteRepository, ProdutoRepository produtoRepository) {
        this.clienteRepository = clienteRepository;
        this.produtoRepository = produtoRepository;
    }

    @PostMapping("/validar")
    public ResponseEntity<ReferenciasDTO.Response> validar(@RequestBody ReferenciasDTO.Request request) {
        Long tenantId = getCurrentTenantId()
                .orElseThrow(() -> new BusinessException(Constants.TENANT_NOT_FOUND, HttpStatus.UNAUTHORIZED));
        var clientes = clienteRepository.findAllByTenantIdAndIdIn(tenantId, request.clienteIds()).stream()
                .map(c -> new ReferenciasDTO.ClienteRef(c.getId(), c.getAtivo()))
                .toList();
        var produtos = produtoRepository.findAllByTenantIdAndIdIn(tenantId, request.produtoIds()).stream()
                .map(p -> new ReferenciasDTO.ProdutoRef(p.getId(), p.getAtivo(), p.getTipo().name(), p.getNome()))
                .toList();
        return ResponseEntity.ok(new ReferenciasDTO.Response(clientes, produtos));
    }
}
