package com.l.erp.migracaoservice.services;

import com.l.erp.common.api.dto.AuditEventDTO;
import com.l.erp.common.util.Constants;
import com.l.erp.migracaoservice.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Trilha de auditoria (audit.events) dos passos que mexem em dado do tenant: download do export, envio e confirmação do
 * import, prévia do suporte. O ator vem do header do request, então só chamar de dentro dele (nunca de thread @Async).
 * Nunca lança: auditoria é registro, não pode derrubar a operação (mesmo critério do ExportNotificationService).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MigracaoAuditService {

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public void registrar(String acao, String tipoAlvo, Long tenantId, UUID alvoId) {
        try {
            UUID ator = SecurityUtils.getCurrentUserId().orElse(null);
            AuditEventDTO evento = new AuditEventDTO(acao, ator, tipoAlvo, alvoId, Constants.SUCCESS,
                    mapper.writeValueAsString(Map.of("tenantId", tenantId)), null, Instant.now());
            kafka.send(Constants.AUDIT_TOPIC, String.valueOf(ator), mapper.writeValueAsString(evento));
        } catch (RuntimeException e) {
            log.warn("Auditoria {} não publicada (alvo {}): {}", acao, alvoId, e.toString());
        }
    }
}
