package com.l.erp.fiscalservice.api.controllers;

import com.l.erp.common.util.Constants;
import com.l.erp.fiscalservice.api.dto.DocumentoFiscalDTO;
import com.l.erp.fiscalservice.api.dto.DocumentoFiscalRequest;
import com.l.erp.fiscalservice.api.dto.MotorFiscalRequest;
import com.l.erp.fiscalservice.api.dto.OperacaoFiscalDTO;
import com.l.erp.fiscalservice.services.MotorFiscalService;
import com.l.erp.fiscalservice.services.fiscal.TabelaFiscal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint do motor fiscal (Fatia B). Cálculo de SAÍDA por operação, sem persistência.
 *
 * <p>A barreira de autenticação é o gateway (valida o JWT e injeta os headers X-*); este
 * serviço confia neles, como os demais downstream. Erros de cálculo ({@code FiscalException})
 * viram HTTP 400 pelo {@code GlobalExceptionHandler} do common.
 */
@RestController
@RequestMapping("/fiscal")
public class MotorFiscalController {

    private final MotorFiscalService motorFiscal;

    public MotorFiscalController(MotorFiscalService motorFiscal) {
        this.motorFiscal = motorFiscal;
    }

    /** cClassTrib de serviço (tabela de referência, igual para todos os tenants). */
    @GetMapping("/cclasstrib")
    public ResponseEntity<List<TabelaFiscal.CClassTribOpcao>> listarCClassTribServico() {
        return ResponseEntity.ok(motorFiscal.listarCClassTribServico());
    }

    @PostMapping("/calcular")
    public ResponseEntity<OperacaoFiscalDTO> calcular(
            @Valid @RequestBody MotorFiscalRequest req,
            @RequestHeader(name = Constants.HEADER_TENANT_ID, required = false) String tenantId) {
        return ResponseEntity.ok(motorFiscal.calcular(req, tenantId));
    }

    /** Documento inteiro: rateia o cabeçalho nos itens e devolve itens + totais. */
    @PostMapping("/calcular-documento")
    public ResponseEntity<DocumentoFiscalDTO> calcularDocumento(
            @Valid @RequestBody DocumentoFiscalRequest req,
            @RequestHeader(name = Constants.HEADER_TENANT_ID, required = false) String tenantId) {
        return ResponseEntity.ok(motorFiscal.calcularDocumento(req, tenantId));
    }
}
