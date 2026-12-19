package com.l.erp.authservice.api.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.l.erp.authservice.dominio.AsaasApiKeyEvent;
import com.l.erp.authservice.repositorios.AsaasApiKeyEventRepository;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AsaasWebhookControllerTest {

    private static final String TOKEN = "token-teste";

    private final AsaasApiKeyEventRepository repository = mock(AsaasApiKeyEventRepository.class);

    private AsaasWebhookController controller(String token) {
        return new AsaasWebhookController(repository, new ObjectMapper(), token);
    }

    @Test
    void tokenInvalidoRetorna401ENaoGrava() {
        var resp = controller(TOKEN).receber("errado", "{\"event\":\"ACCESS_TOKEN_EXPIRED\"}");

        assertEquals(401, resp.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void semTokenConfiguradoRejeitaTudo() {
        var resp = controller("").receber("", "{\"event\":\"ACCESS_TOKEN_EXPIRED\"}");

        assertEquals(401, resp.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void eventoDeChaveDeApiEhGravado() {
        var resp = controller(TOKEN).receber(TOKEN, "{\"id\":\"evt_1\",\"event\":\"ACCESS_TOKEN_EXPIRING_SOON\"}");

        assertEquals(200, resp.getStatusCode().value());
        ArgumentCaptor<AsaasApiKeyEvent> captor = ArgumentCaptor.forClass(AsaasApiKeyEvent.class);
        verify(repository).save(captor.capture());
        assertEquals("evt_1", captor.getValue().getEventId());
        assertEquals(Constants.ASAAS_EVENT_ACCESS_TOKEN_EXPIRING_SOON, captor.getValue().getEventType());
    }

    @Test
    void eventoNaoRelacionadoEhIgnoradoCom200() {
        var resp = controller(TOKEN).receber(TOKEN, "{\"event\":\"PAYMENT_RECEIVED\"}");

        assertEquals(200, resp.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void retryDoMesmoEventoNaoDuplica() {
        when(repository.existsByEventId("evt_1")).thenReturn(true);

        var resp = controller(TOKEN).receber(TOKEN, "{\"id\":\"evt_1\",\"event\":\"ACCESS_TOKEN_EXPIRED\"}");

        assertEquals(200, resp.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void payloadInvalidoRetorna200SemGravar() {
        var resp = controller(TOKEN).receber(TOKEN, "isso nao e json");

        assertEquals(200, resp.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void severidadePorTipoDeEvento() {
        assertEquals(Constants.SEVERITY_CRITICAL, AsaasWebhookController.severidade(Constants.ASAAS_EVENT_ACCESS_TOKEN_EXPIRED));
        assertEquals(Constants.SEVERITY_WARNING, AsaasWebhookController.severidade(Constants.ASAAS_EVENT_ACCESS_TOKEN_EXPIRING_SOON));
        assertEquals(Constants.SEVERITY_INFO, AsaasWebhookController.severidade("ACCESS_TOKEN_CREATED"));
    }
}
