package com.l.erp.billingservice.services.webhook.handler;

import com.l.erp.billingservice.domain.Commission;
import com.l.erp.billingservice.domain.Subscription;
import com.l.erp.billingservice.domain.SubscriptionStatus;
import com.l.erp.billingservice.infra.asaas.dto.AsaasPaymentData;
import com.l.erp.billingservice.infra.asaas.dto.AsaasSubscriptionData;
import com.l.erp.billingservice.infra.asaas.dto.AsaasWebhookPayload;
import com.l.erp.billingservice.infra.config.DunningProperties;
import com.l.erp.billingservice.repository.CommissionRepository;
import com.l.erp.billingservice.repository.SubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAYMENT_OVERDUE, PAYMENT_DELETED e SUBSCRIPTION_INACTIVATED. */
@ExtendWith(MockitoExtension.class)
class SubscriptionLifecycleHandlersTest {

    @Mock SubscriptionRepository subscriptionRepository;
    @Mock CommissionRepository commissionRepository;

    @Test
    void overdue_ativa_iniciaDunningComOsPrazos() {
        Subscription sub = subscription(SubscriptionStatus.ATIVA);
        sub.setReminderSentAt(OffsetDateTime.now());
        when(subscriptionRepository.findByAsaasSubscriptionId("sub_1")).thenReturn(Optional.of(sub));

        overdueHandler().handle(payment("pay_1", "sub_1"));

        OffsetDateTime inicio = sub.getUpdatedAt();
        assertThat(inicio).isNotNull();
        assertThat(sub.getSuspendAt()).isEqualTo(inicio.plusDays(5));
        assertThat(sub.getCancelAt()).isEqualTo(inicio.plusDays(7));
        assertThat(sub.getGracePeriodExpiresAt()).isEqualTo(sub.getSuspendAt());
        assertThat(sub.getReminderSentAt()).isNull();
        verify(subscriptionRepository).save(sub);
    }

    @Test
    void overdue_foraDeAtiva_ehIgnorado() {
        Subscription sub = subscription(SubscriptionStatus.SUSPENSO);
        when(subscriptionRepository.findByAsaasSubscriptionId("sub_1")).thenReturn(Optional.of(sub));

        overdueHandler().handle(payment("pay_1", "sub_1"));

        assertThat(sub.getSuspendAt()).isNull();
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void overdue_payloadIncompletoOuAssinaturaDesconhecida_falha() {
        when(subscriptionRepository.findByAsaasSubscriptionId("sub_x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> overdueHandler().handle(new AsaasWebhookPayload()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> overdueHandler().handle(payment("pay_1", null)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> overdueHandler().handle(payment("pay_1", "sub_x")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sub_x");
    }

    @Test
    void deleted_cancelaAComissaoDoPagamento() {
        Commission commission = new Commission();
        when(commissionRepository.findByAsaasPaymentId("pay_1")).thenReturn(Optional.of(commission));

        new PaymentDeletedHandler(commissionRepository).handle(payment("pay_1", "sub_1"));

        assertThat(commission.getStatus()).isEqualTo("CANCELADO");
        verify(commissionRepository).save(commission);
    }

    @Test
    void deleted_payloadSemPaymentId_falha() {
        PaymentDeletedHandler handler = new PaymentDeletedHandler(commissionRepository);

        assertThatThrownBy(() -> handler.handle(new AsaasWebhookPayload()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> handler.handle(payment(null, "sub_1")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inactivated_registraAData() {
        Subscription sub = subscription(SubscriptionStatus.ATIVA);
        when(subscriptionRepository.findByAsaasSubscriptionId("sub_1")).thenReturn(Optional.of(sub));

        new SubscriptionInactivatedHandler(subscriptionRepository).handle(inactivation("sub_1"));

        assertThat(sub.getAsaasInactivatedAt()).isNotNull();
        verify(subscriptionRepository).save(sub);
    }

    @Test
    void inactivated_payloadIncompletoOuAssinaturaDesconhecida_falha() {
        SubscriptionInactivatedHandler handler = new SubscriptionInactivatedHandler(subscriptionRepository);
        when(subscriptionRepository.findByAsaasSubscriptionId("sub_x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new AsaasWebhookPayload()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> handler.handle(inactivation(null)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> handler.handle(inactivation("sub_x")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sub_x");
    }

    @Test
    void cadaHandler_declaraSeuEvento() {
        assertThat(overdueHandler().getEventType()).isEqualTo("PAYMENT_OVERDUE");
        assertThat(new PaymentDeletedHandler(commissionRepository).getEventType()).isEqualTo("PAYMENT_DELETED");
        assertThat(new SubscriptionInactivatedHandler(subscriptionRepository).getEventType())
                .isEqualTo("SUBSCRIPTION_INACTIVATED");
    }

    private PaymentOverdueHandler overdueHandler() {
        return new PaymentOverdueHandler(subscriptionRepository, new DunningProperties());
    }

    private static Subscription subscription(String status) {
        Subscription s = new Subscription();
        s.setTenantId(1L);
        s.setStatus(status);
        return s;
    }

    private static AsaasWebhookPayload payment(String paymentId, String subscriptionId) {
        AsaasPaymentData data = new AsaasPaymentData();
        data.setId(paymentId);
        data.setSubscription(subscriptionId);
        AsaasWebhookPayload payload = new AsaasWebhookPayload();
        payload.setPayment(data);
        return payload;
    }

    private static AsaasWebhookPayload inactivation(String subscriptionId) {
        AsaasSubscriptionData data = new AsaasSubscriptionData();
        data.setId(subscriptionId);
        AsaasWebhookPayload payload = new AsaasWebhookPayload();
        payload.setSubscription(data);
        return payload;
    }
}
