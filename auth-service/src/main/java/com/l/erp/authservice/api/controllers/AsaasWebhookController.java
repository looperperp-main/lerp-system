package com.l.erp.authservice.api.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.l.erp.authservice.dominio.AsaasApiKeyEvent;
import com.l.erp.authservice.infra.config.Roles;
import com.l.erp.authservice.repositorios.AsaasApiKeyEventRepository;
import com.l.erp.common.util.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Webhook do Asaas para eventos de chave de API ({@code ACCESS_TOKEN_*}) e a listagem deles no
 * diagnóstico do admin. O webhook de cobrança/transferência vive no billing-service; este é um
 * segundo webhook cadastrado no Asaas, só para o aviso de chave expirando/expirada/desabilitada.
 */
@RestController
public class AsaasWebhookController {

    private static final Logger log = LoggerFactory.getLogger(AsaasWebhookController.class);
    private static final int PAYLOAD_MAX = 4000;
    private static final int LIST_MAX = 100;

    private final AsaasApiKeyEventRepository repository;
    private final ObjectMapper objectMapper;
    private final byte[] expectedToken;

    public AsaasWebhookController(AsaasApiKeyEventRepository repository,
                                  ObjectMapper objectMapper,
                                  // default vazio: sem token configurado o endpoint rejeita tudo (fail-closed)
                                  @Value("${asaas.webhook-token:}") String webhookToken) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.expectedToken = webhookToken.getBytes(StandardCharsets.UTF_8);
    }

    /** Payload ilegível vira null; quem chama decide a resposta. */
    private JsonNode lerJson(String rawPayload) {
        try {
            return objectMapper.readTree(rawPayload);
        } catch (Exception e) {
            return null;
        }
    }

    @PostMapping("/auth/webhooks/asaas")
    public ResponseEntity<Void> receber(
            @RequestHeader(value = Constants.HEADER_ASAAS_ACCESS_TOKEN, required = false) String token,
            @RequestBody String rawPayload) {
        byte[] received = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
        if (expectedToken.length == 0 || !MessageDigest.isEqual(expectedToken, received)) {
            log.warn("Webhook Asaas (chave de API) rejeitado — token ausente ou inválido");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        JsonNode json = lerJson(rawPayload);
        if (json == null) {
            // 200 para o Asaas não pausar a fila por causa de lixo; só registramos
            log.warn("Webhook Asaas (chave de API) com payload inválido — ignorado, tamanho={}", rawPayload.length());
            return ResponseEntity.ok().build();
        }

        String eventType = json.path("event").asText(null);
        if (eventType == null || !eventType.startsWith(Constants.ASAAS_EVENT_ACCESS_TOKEN_PREFIX)) {
            log.info("Webhook Asaas ignorado no auth-service — evento {} não é de chave de API", eventType);
            return ResponseEntity.ok().build();
        }

        String eventId = json.path("id").asText(null);
        if (eventId != null && repository.existsByEventId(eventId)) {
            return ResponseEntity.ok().build(); // retry do Asaas
        }

        AsaasApiKeyEvent event = new AsaasApiKeyEvent();
        event.setEventId(eventId);
        event.setEventType(eventType);
        event.setPayload(rawPayload.length() > PAYLOAD_MAX ? rawPayload.substring(0, PAYLOAD_MAX) : rawPayload);
        event.setReceivedAt(OffsetDateTime.now());
        repository.save(event);

        log.warn("Evento de chave de API do Asaas recebido — {}", eventType);
        return ResponseEntity.ok().build();
    }

    public record ChaveApiEventoDTO(String id, String evento, String severidade, String recebidoEm, String payload) {}

    @GetMapping("/auth/diagnostics/chaves-api")
    @Secured(Roles.APP_OWNER)
    public ResponseEntity<List<ChaveApiEventoDTO>> listar() {
        List<ChaveApiEventoDTO> result = repository.findAllByOrderByReceivedAtDesc(PageRequest.of(0, LIST_MAX))
                .stream()
                .map(e -> new ChaveApiEventoDTO(e.getId().toString(), e.getEventType(), severidade(e.getEventType()),
                        e.getReceivedAt().toString(), e.getPayload()))
                .toList();
        return ResponseEntity.ok(result);
    }

    static String severidade(String eventType) {
        return switch (eventType) {
            case Constants.ASAAS_EVENT_ACCESS_TOKEN_EXPIRED, Constants.ASAAS_EVENT_ACCESS_TOKEN_DISABLED,
                 Constants.ASAAS_EVENT_ACCESS_TOKEN_DELETED -> Constants.SEVERITY_CRITICAL;
            case Constants.ASAAS_EVENT_ACCESS_TOKEN_EXPIRING_SOON -> Constants.SEVERITY_WARNING;
            default -> Constants.SEVERITY_INFO;
        };
    }
}
