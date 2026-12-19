package com.l.erp.authservice.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Evento de chave de API do Asaas (ACCESS_TOKEN_*) recebido por webhook. Só registro para o
 * diagnóstico do admin avisar de chave expirando/expirada/desabilitada.
 */
@Getter
@Setter
@Entity
@Table(name = "asaas_api_key_event", schema = "auth")
public class AsaasApiKeyEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "event_id", length = 100)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 60)
    private String eventType;

    @Column(name = "payload", length = Integer.MAX_VALUE)
    private String payload;

    @Column(name = "received_at", nullable = false)
    private OffsetDateTime receivedAt;
}
