package com.l.erp.billingservice.services;

import com.l.erp.billingservice.api.dto.CancelSubscriptionResponse;
import com.l.erp.billingservice.domain.Subscription;
import com.l.erp.billingservice.domain.SubscriptionStatus;
import com.l.erp.billingservice.infra.asaas.AsaasGateway;
import com.l.erp.billingservice.infra.kafka.KafkaBillingProducerService;
import com.l.erp.billingservice.repository.CommissionRepository;
import com.l.erp.billingservice.repository.SubscriptionRepository;
import com.l.erp.billingservice.services.webhook.handler.PaymentReceivedHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.l.erp.billingservice.api.dto.AssinaturaResumoDTO;
import com.l.erp.billingservice.api.dto.CobrancaAdminDTO;
import com.l.erp.billingservice.api.dto.ReprocessResultDTO;
import com.l.erp.billingservice.domain.Commission;
import com.l.erp.billingservice.infra.asaas.dto.AsaasPaymentResponse;
import com.l.erp.billingservice.infra.asaas.dto.AsaasWebhookPayload;
import com.l.erp.common.util.Constants;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    @Mock SubscriptionRepository subscriptionRepository;
    @Mock CommissionRepository commissionRepository;
    @Mock AsaasGateway asaasGateway;
    @Mock PaymentReceivedHandler paymentReceivedHandler;
    @Mock KafkaBillingProducerService kafkaProducer;

    private Subscription sub(String status, String asaasId) {
        Subscription s = new Subscription();
        s.setTenantId(1L);
        s.setStatus(status);
        s.setAsaasSubscriptionId(asaasId);
        s.setNextDueDate(OffsetDateTime.now().plusDays(20));
        return s;
    }

    @Test
    void cancela_chamaAsaas_eMarcaCancelamentoSolicitado() {
        SubscriptionService service = new SubscriptionService(subscriptionRepository, commissionRepository, asaasGateway, paymentReceivedHandler, kafkaProducer);
        Subscription s = sub(SubscriptionStatus.ATIVA, "sub_1");
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(s));

        CancelSubscriptionResponse resp = service.cancelForTenant(1L);

        verify(asaasGateway).cancelSubscription("sub_1");
        assertThat(s.getStatus()).isEqualTo(SubscriptionStatus.CANCELAMENTO_SOLICITADO);
        assertThat(resp.status()).isEqualTo(SubscriptionStatus.CANCELAMENTO_SOLICITADO);
        assertThat(resp.acessoAte()).isEqualTo(s.getNextDueDate());
    }

    @Test
    void cancela_ignoraAssinaturaNaoCancelavel_eRegistraUpdatedAt() {
        SubscriptionService service = new SubscriptionService(subscriptionRepository, commissionRepository, asaasGateway, paymentReceivedHandler, kafkaProducer);
        Subscription pendente = sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_pendente");
        Subscription ativa = sub(SubscriptionStatus.ATIVA, "sub_ativa");
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(pendente, ativa));

        service.cancelForTenant(1L);

        verify(asaasGateway).cancelSubscription("sub_ativa");
        assertThat(pendente.getStatus()).isEqualTo(SubscriptionStatus.AGUARDANDO_PAGAMENTO);
        assertThat(ativa.getUpdatedAt()).isNotNull();
    }

    @Test
    void idempotente_jaCancelando_naoChamaAsaas() {
        SubscriptionService service = new SubscriptionService(subscriptionRepository, commissionRepository, asaasGateway, paymentReceivedHandler, kafkaProducer);
        Subscription s = sub(SubscriptionStatus.CANCELAMENTO_SOLICITADO, "sub_1");
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(s));

        CancelSubscriptionResponse resp = service.cancelForTenant(1L);

        verify(asaasGateway, never()).cancelSubscription(anyString());
        assertThat(resp.status()).isEqualTo(SubscriptionStatus.CANCELAMENTO_SOLICITADO);
    }

    @Test
    void semAssinaturaCancelavel_404() {
        SubscriptionService service = new SubscriptionService(subscriptionRepository, commissionRepository, asaasGateway, paymentReceivedHandler, kafkaProducer);
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.cancelForTenant(1L))
                .isInstanceOf(ResponseStatusException.class);
        verify(asaasGateway, never()).cancelSubscription(anyString());
    }

    private final UUID id = UUID.randomUUID();

    private SubscriptionService service() {
        return new SubscriptionService(subscriptionRepository, commissionRepository, asaasGateway, paymentReceivedHandler, kafkaProducer);
    }

    private static AsaasPaymentResponse cobranca(String status) {
        return new AsaasPaymentResponse("pay_1", status, new BigDecimal("179.00"), LocalDate.of(2026, 7, 24),
                "https://asaas/invoice", null);
    }

    @Test
    void resumo_semAssinatura_vemVazio() {
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of());

        assertThat(service().getResumoAssinatura(1L))
                .isEqualTo(new AssinaturaResumoDTO(null, null, null, null, null, null, null, null));
    }

    @Test
    void resumo_traduzStatusParaRotulo() {
        String[][] casos = {
                {SubscriptionStatus.ATIVA, "Em dia"},
                {SubscriptionStatus.AGUARDANDO_PAGAMENTO, "Aguardando pagamento"},
                {SubscriptionStatus.SUSPENSO, "Suspenso"},
                {SubscriptionStatus.CANCELAMENTO_SOLICITADO, "Cancelamento solicitado"},
                {SubscriptionStatus.CANCELADO, "Cancelado"},
                {"OUTRO", "OUTRO"}};
        for (String[] caso : casos) {
            when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(sub(caso[0], "sub_1")));

            AssinaturaResumoDTO resumo = service().getResumoAssinatura(1L);

            assertThat(resumo.status()).isEqualTo(caso[0]);
            assertThat(resumo.statusCobranca()).isEqualTo(caso[1]);
            assertThat(resumo.ultimoRepasseValor()).isNull();
            assertThat(resumo.ultimoRepassePeriodo()).isNull();
        }
    }

    @Test
    void resumo_trazOUltimoRepassePago() {
        Subscription s = sub(SubscriptionStatus.ATIVA, "sub_1");
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(s));
        Commission antiga = new Commission();
        antiga.setAmount(new BigDecimal("1.00"));
        antiga.setPeriod("2026-04");
        antiga.setPaidAt(OffsetDateTime.now().minusDays(40));
        Commission recente = new Commission();
        recente.setAmount(new BigDecimal("2.00"));
        recente.setPeriod("2026-05");
        recente.setPaidAt(OffsetDateTime.now().minusDays(10));
        when(commissionRepository.findByTenantIdAndStatus(1L, "PAGO")).thenReturn(List.of(recente, antiga));

        AssinaturaResumoDTO resumo = service().getResumoAssinatura(1L);

        assertThat(resumo.ultimoRepasseValor()).isEqualByComparingTo("2.00");
        assertThat(resumo.ultimoRepassePeriodo()).isEqualTo("2026-05");
        assertThat(resumo.nextDueDate()).isEqualTo(s.getNextDueDate());
    }

    @Test
    void reprocessarPagamento_pago_repassaOsDadosAoHandler() {
        when(asaasGateway.getFirstPayment("sub_1")).thenReturn(cobranca("CONFIRMED"));

        assertThat(service().reprocessarPagamento(sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_1"))).isTrue();

        ArgumentCaptor<AsaasWebhookPayload> captor = ArgumentCaptor.forClass(AsaasWebhookPayload.class);
        verify(paymentReceivedHandler).handle(captor.capture());
        AsaasWebhookPayload payload = captor.getValue();
        assertThat(payload.getEvent()).isEqualTo(Constants.ASAAS_EVENT_PAYMENT_RECEIVED);
        assertThat(payload.getPayment().getId()).isEqualTo("pay_1");
        assertThat(payload.getPayment().getSubscription()).isEqualTo("sub_1");
        assertThat(payload.getPayment().getStatus()).isEqualTo("CONFIRMED");
        assertThat(payload.getPayment().getValue()).isEqualByComparingTo("179.00");
    }

    @Test
    void reprocessarPagamento_semCobrancaPaga_naoAtiva() {
        when(asaasGateway.getFirstPayment("sub_1")).thenReturn(null, cobranca("PENDING"));
        Subscription s = sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_1");

        assertThat(service().reprocessarPagamento(s)).isFalse();
        assertThat(service().reprocessarPagamento(s)).isFalse();
        verifyNoInteractions(paymentReceivedHandler);
    }

    @Test
    void reprocessar_jaAtivaOuSemVinculo() {
        when(subscriptionRepository.findById(id)).thenReturn(
                Optional.of(sub(SubscriptionStatus.ATIVA, "sub_1")),
                Optional.of(sub(SubscriptionStatus.SUSPENSO, null)),
                Optional.empty());

        ReprocessResultDTO ativa = service().reprocessar(id);
        assertThat(ativa.ativada()).isFalse();
        assertThat(ativa.status()).isEqualTo(SubscriptionStatus.ATIVA);
        assertThatThrownBy(() -> service().reprocessar(id)).hasMessageContaining("409");
        assertThatThrownBy(() -> service().reprocessar(id)).hasMessageContaining("404");
        verifyNoInteractions(asaasGateway);
    }

    @Test
    void reprocessar_pago_auditaEDevolveStatusRecarregado() {
        Subscription antes = sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_1");
        antes.setId(id);
        when(subscriptionRepository.findById(id)).thenReturn(
                Optional.of(antes), Optional.of(sub(SubscriptionStatus.ATIVA, "sub_1")));
        when(asaasGateway.getFirstPayment("sub_1")).thenReturn(cobranca("RECEIVED"));

        ReprocessResultDTO result = service().reprocessar(id);

        assertThat(result.ativada()).isTrue();
        assertThat(result.status()).isEqualTo(SubscriptionStatus.ATIVA);
        assertThat(result.mensagem()).contains("reprocessada");
        verify(kafkaProducer).sendAuditEvent(eq(Constants.ASSINATURA_REPROCESS), eq(Constants.SYSTEM_ACTOR_ID),
                eq(Constants.ASSINATURA), eq(id), eq(Constants.SUCCESS),
                eq("{\"tenantId\":1,\"ativada\":true}"), any());
    }

    @Test
    void reprocessar_naoPago_explicaEMantemStatus() {
        when(subscriptionRepository.findById(id))
                .thenReturn(Optional.of(sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_1")), Optional.empty());
        when(asaasGateway.getFirstPayment("sub_1")).thenReturn(cobranca("PENDING"));

        ReprocessResultDTO result = service().reprocessar(id);

        assertThat(result.ativada()).isFalse();
        assertThat(result.status()).isEqualTo(SubscriptionStatus.AGUARDANDO_PAGAMENTO);
        assertThat(result.mensagem()).contains("ainda não consta");
    }

    @Test
    void listarCobrancas_mapeiaAsCobrancasDoAsaas() {
        when(subscriptionRepository.findById(id)).thenReturn(Optional.of(sub(SubscriptionStatus.ATIVA, "sub_1")));
        when(asaasGateway.listPayments("sub_1")).thenReturn(List.of(cobranca("RECEIVED")));

        assertThat(service().listarCobrancas(id)).containsExactly(new CobrancaAdminDTO("pay_1", "RECEIVED",
                new BigDecimal("179.00"), LocalDate.of(2026, 7, 24), "https://asaas/invoice"));
    }

    @Test
    void listarCobrancas_semVinculoOuInexistente() {
        when(subscriptionRepository.findById(id))
                .thenReturn(Optional.of(sub(SubscriptionStatus.ATIVA, null)), Optional.empty());

        assertThat(service().listarCobrancas(id)).isEmpty();
        assertThatThrownBy(() -> service().listarCobrancas(id)).hasMessageContaining("404");
    }

    @Test
    void cancelForAdmin_cancelaEAudita() {
        Subscription s = sub(SubscriptionStatus.SUSPENSO, "sub_1");
        s.setId(id);
        when(subscriptionRepository.findById(id)).thenReturn(Optional.of(s));

        CancelSubscriptionResponse resp = service().cancelForAdmin(id);

        verify(asaasGateway).cancelSubscription("sub_1");
        verify(subscriptionRepository).save(s);
        assertThat(s.getStatus()).isEqualTo(SubscriptionStatus.CANCELAMENTO_SOLICITADO);
        assertThat(s.getUpdatedAt()).isNotNull();
        assertThat(resp.status()).isEqualTo(SubscriptionStatus.CANCELAMENTO_SOLICITADO);
        assertThat(resp.acessoAte()).isEqualTo(s.getNextDueDate());
        verify(kafkaProducer).sendAuditEvent(eq(Constants.ASSINATURA_CANCEL_ADMIN), eq(Constants.SYSTEM_ACTOR_ID),
                eq(Constants.ASSINATURA), eq(id), eq(Constants.SUCCESS), eq("{\"tenantId\":1}"), any());
    }

    @Test
    void cancelForAdmin_jaCanceladaOuCancelando_devolveEstadoSemTocarNoAsaas() {
        Subscription cancelando = sub(SubscriptionStatus.CANCELAMENTO_SOLICITADO, "sub_1");
        Subscription cancelada = sub(SubscriptionStatus.CANCELADO, "sub_1");
        when(subscriptionRepository.findById(id)).thenReturn(Optional.of(cancelando), Optional.of(cancelada));

        assertThat(service().cancelForAdmin(id).acessoAte()).isEqualTo(cancelando.getNextDueDate());
        assertThat(service().cancelForAdmin(id).status()).isEqualTo(SubscriptionStatus.CANCELADO);
        verifyNoInteractions(asaasGateway, kafkaProducer);
    }

    @Test
    void cancelForAdmin_naoCancelavelOuInexistente() {
        when(subscriptionRepository.findById(id)).thenReturn(
                Optional.of(sub(SubscriptionStatus.AGUARDANDO_PAGAMENTO, "sub_1")), Optional.empty());

        assertThatThrownBy(() -> service().cancelForAdmin(id)).hasMessageContaining("409");
        assertThatThrownBy(() -> service().cancelForAdmin(id)).hasMessageContaining("404");
        verifyNoInteractions(asaasGateway);
    }

    @Test
    void cancelamentos_semVinculoComAsaas_naoChamamOGateway() {
        Subscription porTenant = sub(SubscriptionStatus.ATIVA, null);
        when(subscriptionRepository.findByTenantId(1L)).thenReturn(List.of(porTenant));
        when(subscriptionRepository.findById(id)).thenReturn(Optional.of(sub(SubscriptionStatus.ATIVA, null)));

        service().cancelForTenant(1L);
        service().cancelForAdmin(id);

        verifyNoInteractions(asaasGateway);
    }
}
