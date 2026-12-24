package com.l.erp.cadastroservice.api.controllers;

import com.l.erp.cadastroservice.api.dto.ReferenciasDTO;
import com.l.erp.cadastroservice.repository.ClienteRepository;
import com.l.erp.cadastroservice.repository.CondicaoPagamentoRepository;
import com.l.erp.cadastroservice.repository.DepositoRepository;
import com.l.erp.cadastroservice.repository.ProdutoRepository;
import com.l.erp.cadastroservice.repository.TransportadoraRepository;
import com.l.erp.cadastroservice.repository.VendedorRepository;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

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
    private final VendedorRepository vendedorRepository;
    private final CondicaoPagamentoRepository condicaoPagamentoRepository;
    private final TransportadoraRepository transportadoraRepository;
    private final DepositoRepository depositoRepository;

    public ReferenciasInternoController(ClienteRepository clienteRepository, ProdutoRepository produtoRepository,
                                        VendedorRepository vendedorRepository,
                                        CondicaoPagamentoRepository condicaoPagamentoRepository,
                                        TransportadoraRepository transportadoraRepository,
                                        DepositoRepository depositoRepository) {
        this.clienteRepository = clienteRepository;
        this.produtoRepository = produtoRepository;
        this.vendedorRepository = vendedorRepository;
        this.condicaoPagamentoRepository = condicaoPagamentoRepository;
        this.transportadoraRepository = transportadoraRepository;
        this.depositoRepository = depositoRepository;
    }

    @PostMapping("/validar")
    public ResponseEntity<ReferenciasDTO.Response> validar(@RequestBody ReferenciasDTO.Request request) {
        Long tenantId = getCurrentTenantId()
                .orElseThrow(() -> new BusinessException(Constants.TENANT_NOT_FOUND, HttpStatus.UNAUTHORIZED));
        var clientes = clienteRepository.findAllByTenantIdAndIdIn(tenantId, request.clienteIds()).stream()
                .map(c -> new ReferenciasDTO.ClienteRef(c.getId(), c.getAtivo()))
                .toList();
        var produtos = produtoRepository.findAllByTenantIdAndIdIn(tenantId, request.produtoIds()).stream()
                .map(p -> new ReferenciasDTO.ProdutoRef(p.getId(), p.getAtivo(), p.getTipo().name(), p.getNome(), p.getCodigoServico()))
                .toList();
        List<String> invalidas = new ArrayList<>();
        if (request.vendedorId() != null && !vendedorRepository.findByIdAndTenantId(request.vendedorId(), tenantId)
                .map(v -> Boolean.TRUE.equals(v.getAtivo())).orElse(false)) {
            invalidas.add(Constants.REFERENCIA_VENDEDOR);
        }
        if (request.condicaoPagamentoId() != null && !condicaoPagamentoRepository
                .findByIdAndTenantId(request.condicaoPagamentoId(), tenantId)
                .map(c -> Boolean.TRUE.equals(c.getAtivo())).orElse(false)) {
            invalidas.add(Constants.REFERENCIA_CONDICAO_PAGAMENTO);
        }
        if (request.transportadoraId() != null && !transportadoraRepository
                .findByIdAndTenantId(request.transportadoraId(), tenantId)
                .map(t -> Boolean.TRUE.equals(t.getAtivo())).orElse(false)) {
            invalidas.add(Constants.REFERENCIA_TRANSPORTADORA);
        }
        if (request.depositoId() != null && !depositoRepository.findByTenantIdAndId(tenantId, request.depositoId())
                .map(d -> Boolean.TRUE.equals(d.getAtivo())).orElse(false)) {
            invalidas.add(Constants.REFERENCIA_DEPOSITO);
        }
        return ResponseEntity.ok(new ReferenciasDTO.Response(clientes, produtos, invalidas));
    }
}
