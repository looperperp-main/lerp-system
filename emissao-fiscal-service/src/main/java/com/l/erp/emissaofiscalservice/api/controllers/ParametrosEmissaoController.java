package com.l.erp.emissaofiscalservice.api.controllers;

import com.l.erp.emissaofiscalservice.api.dto.ParametrosEmissaoDTO;
import com.l.erp.emissaofiscalservice.services.nfse.ParametrosEmissaoService;
import com.l.erp.emissaofiscalservice.util.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Parâmetros globais de emissão: só o operador da plataforma, porque afetam todos os clientes. */
@RestController
@RequestMapping("/emissao/parametros")
public class ParametrosEmissaoController {

    private final ParametrosEmissaoService service;

    public ParametrosEmissaoController(ParametrosEmissaoService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_APP_OWNER')")
    public ParametrosEmissaoDTO.Response consultar() {
        return service.consultar();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('ROLE_APP_OWNER')")
    public ParametrosEmissaoDTO.Response salvar(@RequestBody ParametrosEmissaoDTO request) {
        return service.salvar(request, SecurityUtils.getCurrentUserId().map(UUID::fromString).orElse(null));
    }

    /** Lido pelos serviços internos antes de pedir uma emissão. */
    @GetMapping("/ambiente")
    @PreAuthorize("hasAuthority('INTERNAL')")
    public ParametrosEmissaoDTO.Ambiente ambiente() {
        return new ParametrosEmissaoDTO.Ambiente(service.ambiente());
    }
}
