package com.l.erp.authservice.services.audit;

import com.l.erp.authservice.api.dto.CurrentUser;
import com.l.erp.authservice.api.dto.audit.AuditLogDTO;
import com.l.erp.authservice.api.mappers.AuditMapper;
import com.l.erp.authservice.dominio.audit.AuditLog;
import com.l.erp.authservice.repositorios.audit.AuditRepository;
import com.l.erp.authservice.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuditService {

    private static final ZoneId ZONA_BR = ZoneId.of("America/Sao_Paulo");
    private static final Instant SEM_LIMITE_FINAL = Instant.parse("9999-01-01T00:00:00Z");

    private final Logger logger = LoggerFactory.getLogger(AuditService.class);

    private final AuditRepository auditRepository;

    private final AuditMapper auditMapper;

    public AuditService(
            AuditRepository auditRepository,
            AuditMapper auditMapper
    ) {
        this.auditRepository = auditRepository;
        this.auditMapper = auditMapper;
    }

    /**
     * Registra um evento de auditoria
     * @param action ação
     * @param targetType Tipo do Alvo
     * @param targetId Id do Alvo
     * @param result resultado
     * @param detailsJson destlhes em Json se necessário
     * @param correlationId correlation ID
     */
    public void logAuditEvent(String action, String targetType, UUID targetId, String result, String detailsJson, UUID correlationId) {
        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();

        logAuditEventWithActor(action, currentUser.id(), targetType, targetId, result, detailsJson, correlationId);
    }

    /**
     * Registra um evento de auditoria com o actor explícito (para casos onde não há contexto de segurança)
     * @param action ação
     * @param actorUserId ID do usuário que executou a ação
     * @param targetType Tipo do Alvo
     * @param targetId Id do Alvo
     * @param result resultado
     * @param detailsJson detalhes em Json se necessário
     * @param correlationId correlation ID
     */
    public void logAuditEventWithActor(String action, UUID actorUserId, String targetType, UUID targetId, String result, String detailsJson, UUID correlationId) {
        AuditLog auditLog = new AuditLog();
        auditLog.setAction(action);
        auditLog.setActorUserId(actorUserId);
        auditLog.setTargetType(targetType);
        auditLog.setTargetId(targetId);
        auditLog.setResult(result);
        auditLog.setDetailsJson(Optional.ofNullable(detailsJson).orElse("{}"));
        auditLog.setCorrelationId(correlationId);
        auditLog.setEventDate(Instant.now());
        auditRepository.save(auditLog);
        logger.info("Audit event logged: {}", auditLog);
    }

    /**
     * Registra um evento de auditoria com o actor explícito (para casos onde não há contexto de segurança)
     * @param action ação
     * @param actorUserId ID do usuário que executou a ação
     * @param targetType Tipo do Alvo
     * @param targetId Id do Alvo
     * @param result resultado
     * @param detailsJson detalhes em Json se necessário
     * @param correlationId correlation ID
     */
    public void logAuditEventWithActorAndTimestamp(String action, UUID actorUserId, String targetType, UUID targetId, String result, String detailsJson, UUID correlationId, Instant timestamp) {
        AuditLog auditLog = new AuditLog();
        auditLog.setAction(action);
        auditLog.setActorUserId(actorUserId);
        auditLog.setTargetType(targetType);
        auditLog.setTargetId(targetId);
        auditLog.setResult(result);
        auditLog.setDetailsJson(Optional.ofNullable(detailsJson).orElse("{}"));
        auditLog.setCorrelationId(correlationId);
        auditLog.setEventDate(timestamp);
        auditRepository.save(auditLog);
        logger.info("Audit event logged: {}, Timestampo: {}", auditLog, timestamp);
    }

    /**
     * Logs de auditoria com filtros opcionais.
     * @param targetType tipo do alvo (ex.: USER); opcional
     * @param targetId id do alvo (Visão 360 do tenant); opcional
     * @param actorName trecho do nome de quem executou a ação; opcional
     * @param action trecho do nome da ação, sem diferenciar maiúsculas; opcional
     * @param dataInicio primeiro dia do período, no fuso do Brasil; opcional
     * @param dataFim último dia do período (inclusive); opcional
     * @param pageable paginável
     * @return página filtrada
     */
    public Page<AuditLogDTO> getAuditLogs(String targetType, UUID targetId, String actorName, String action,
                                          LocalDate dataInicio, LocalDate dataFim, Pageable pageable) {
        Instant de = dataInicio == null ? Instant.EPOCH : dataInicio.atStartOfDay(ZONA_BR).toInstant();
        Instant ate = dataFim == null ? SEM_LIMITE_FINAL : dataFim.plusDays(1).atStartOfDay(ZONA_BR).toInstant();
        String acao = action == null ? "" : action.trim();
        String nome = actorName == null ? "" : actorName.trim();
        return auditRepository.search(targetType, targetId, nome, acao, de, ate, pageable)
                .map(auditMapper::toAuditLogDTO);
    }

    /** Linha do tempo de uma operação (rastreador por correlationId — diagnóstico). */
    public List<AuditLogDTO> getAuditTrace(UUID correlationId) {
        return auditRepository.findByCorrelationIdOrderByEventDateAsc(correlationId).stream()
                .map(auditMapper::toAuditLogDTO)
                .toList();
    }
}
