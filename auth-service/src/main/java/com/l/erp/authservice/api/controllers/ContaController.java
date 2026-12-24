package com.l.erp.authservice.api.controllers;

import com.l.erp.authservice.api.dto.conta.LoginRecenteDTO;
import com.l.erp.authservice.api.dto.conta.TrocarSenhaRequest;
import com.l.erp.authservice.services.ContaService;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Sem permissão específica: qualquer usuário autenticado gerencia a própria conta. */
@RestController
@RequestMapping("/auth/me")
public class ContaController {

    private final ContaService contaService;

    public ContaController(ContaService contaService) {
        this.contaService = contaService;
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> trocarSenha(@RequestBody @Valid TrocarSenhaRequest request) {
        contaService.trocarSenha(usuarioLogado(), request.senhaAtual(), request.novaSenha(),
                request.confirmacaoSenha());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/logins")
    public ResponseEntity<List<LoginRecenteDTO>> logins() {
        return ResponseEntity.ok(contaService.loginsRecentes(usuarioLogado()));
    }

    private UUID usuarioLogado() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(Constants.USUARIO_NAO_AUTENTICADO, HttpStatus.UNAUTHORIZED));
    }
}
