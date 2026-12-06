package com.l.erp.cadastroservice.api.controllers;

import com.l.erp.cadastroservice.api.dto.EstabelecimentoProprioResponseDTO;
import com.l.erp.cadastroservice.domain.Endereco;
import com.l.erp.cadastroservice.domain.Estabelecimento;
import com.l.erp.cadastroservice.services.EstabelecimentoService;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static com.l.erp.cadastroservice.util.SecurityUtils.getCurrentTenantId;

/**
 * Endpoint tenant-wide (fora do path /pessoas/{pessoaId}) pro operacoes-service achar o
 * estabelecimento emitente do tenant no faturamento (Fase 6, spec/estabelecimentos-filiais.md §6.1).
 */
@RestController
@RequestMapping("/api/v1/estabelecimentos")
public class EstabelecimentoProprioController {

    private final EstabelecimentoService estabelecimentoService;

    public EstabelecimentoProprioController(EstabelecimentoService estabelecimentoService) {
        this.estabelecimentoService = estabelecimentoService;
    }

    /**
     * Sem parâmetros devolve a matriz própria. Com {@code estabelecimentoId} (ou {@code depositoId}, que aponta
     * pro estabelecimento do depósito) devolve esse emitente — a filial também emite nota.
     */
    @GetMapping("/proprio")
    public ResponseEntity<EstabelecimentoProprioResponseDTO> buscarProprio(
            @RequestParam(required = false) UUID estabelecimentoId, @RequestParam(required = false) UUID depositoId) {
        Long tenantId = getCurrentTenantId().orElseThrow(() -> new BusinessException(Constants.TENANT_NOT_FOUND, HttpStatus.UNAUTHORIZED));
        Estabelecimento estabelecimento = estabelecimentoService.buscarEmitente(tenantId, estabelecimentoId, depositoId);
        return ResponseEntity.ok(new EstabelecimentoProprioResponseDTO(
                estabelecimento.getPessoa().getId(), estabelecimento.getCrt(),
                ufDoEmitente(estabelecimento, tenantId, estabelecimentoId != null || depositoId != null)));
    }

    // Consulta simples (cadastro de produto só quer o CRT): sem endereço não derruba a resposta. Emitente escolhido
    // (filial/depósito) é cálculo fiscal: sem endereço o erro sobe, pra nunca cair na UF da matriz em silêncio.
    private String ufDoEmitente(Estabelecimento estabelecimento, Long tenantId, boolean emitenteEscolhido) {
        if (emitenteEscolhido) {
            return estabelecimentoService.enderecoFiscal(estabelecimento.getId(), tenantId).getUf();
        }
        try {
            Endereco endereco = estabelecimentoService.enderecoFiscal(estabelecimento.getId(), tenantId);
            return endereco != null ? endereco.getUf() : null;
        } catch (BusinessException e) {
            return null;
        }
    }
}
