package com.l.erp.authservice.api.controllers;

import com.l.erp.authservice.api.dto.audit.AuditLogDTO;
import com.l.erp.authservice.infra.config.Roles;
import com.l.erp.authservice.services.audit.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuditController {

    private final Logger log = LoggerFactory.getLogger(AuditController.class);

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/audits")
    @Secured(Roles.APP_OWNER)
    public ResponseEntity<Page<AuditLogDTO>> getAudits(
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) UUID targetId,
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @PageableDefault(size = 25, sort = "eventDate", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("REST request to get audits (targetType={}, targetId={}, actorUserId={}, de={}, ate={})",
                targetType, targetId, actorUserId, dataInicio, dataFim);
        return ResponseEntity.ok(auditService.getAuditLogs(
                targetType, targetId, actorUserId, action, dataInicio, dataFim, pageable));
    }

    /** Rastreador: linha do tempo de uma operação por correlationId (diagnóstico). */
    @GetMapping("/audits/trace/{correlationId}")
    @Secured(Roles.APP_OWNER)
    public ResponseEntity<List<AuditLogDTO>> getTrace(@PathVariable UUID correlationId) {
        log.debug("REST request to trace correlationId={}", correlationId);
        return ResponseEntity.ok(auditService.getAuditTrace(correlationId));
    }
}
