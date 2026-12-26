package com.l.erp.billingservice.services;

import com.l.erp.billingservice.api.dto.PlanRequest;
import com.l.erp.billingservice.domain.Plan;
import com.l.erp.billingservice.infra.kafka.KafkaBillingProducerService;
import com.l.erp.billingservice.repository.PlanRepository;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanServiceTest {

    @Mock PlanRepository planRepository;
    @Mock KafkaBillingProducerService kafkaProducer;
    @InjectMocks PlanService service;

    private final UUID planId = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final UUID correlation = UUID.randomUUID();
    private static final PlanRequest REQUEST =
            new PlanRequest("Pro", "PRO", "YEARLY", new BigDecimal("1790.00"), "Plano anual");

    @Test
    void consultas_devolvemOQueORepositorioTraz() {
        Page<Plan> ativos = new PageImpl<>(List.of(plan(true)));
        Page<Plan> todos = new PageImpl<>(List.of(plan(false)));
        Plan plan = plan(true);
        when(planRepository.findByActiveTrue(Pageable.unpaged())).thenReturn(ativos);
        when(planRepository.findAll(Pageable.unpaged())).thenReturn(todos);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));

        assertThat(service.getPlansAtivos(Pageable.unpaged())).isSameAs(ativos);
        assertThat(service.getAllPlans(Pageable.unpaged())).isSameAs(todos);
        assertThat(service.findById(planId)).isSameAs(plan);
    }

    @Test
    void planoInexistente_404() {
        when(planRepository.findById(planId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(planId)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.updatePlan(planId, REQUEST, null, null))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.toggleActive(planId, null, null))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void createPlan_gravaCamposEAudita() {
        when(planRepository.save(any())).thenAnswer(inv -> {
            Plan p = inv.getArgument(0);
            p.setId(planId);
            return p;
        });

        Plan saved = service.createPlan(REQUEST, actor.toString(), correlation.toString());

        assertCamposDoRequest(saved);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo(actor.toString());
        verify(kafkaProducer).sendAuditEvent(Constants.PLAN_CREATION, actor, Constants.PLAN, planId,
                Constants.SUCCESS, "{\"name\":\"Pro\"}", correlation);
    }

    @Test
    void updatePlan_gravaCamposEAudita() {
        Plan plan = plan(true);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(planRepository.save(plan)).thenReturn(plan);

        // ator inválido e correlação em branco viram null na auditoria
        Plan saved = service.updatePlan(planId, REQUEST, "nao-e-uuid", " ");

        assertThat(saved).isSameAs(plan);
        assertCamposDoRequest(saved);
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getUpdatedBy()).isEqualTo("nao-e-uuid");
        verify(kafkaProducer).sendAuditEvent(Constants.PLAN_UPDATE, null, Constants.PLAN, planId,
                Constants.SUCCESS, "{\"name\":\"Pro\"}", null);
    }

    @Test
    void toggleActive_alternaEAuditaAcaoCerta() {
        Plan plan = plan(true);
        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(planRepository.save(plan)).thenReturn(plan);

        assertThat(service.toggleActive(planId, actor.toString(), null).isActive()).isFalse();
        verify(kafkaProducer).sendAuditEvent("DEACTIVATE_PLAN", actor, Constants.PLAN, planId,
                Constants.SUCCESS, null, null);

        assertThat(service.toggleActive(planId, actor.toString(), null).isActive()).isTrue();
        verify(kafkaProducer).sendAuditEvent("ACTIVATE_PLAN", actor, Constants.PLAN, planId,
                Constants.SUCCESS, null, null);
        assertThat(plan.getUpdatedAt()).isNotNull();
        assertThat(plan.getUpdatedBy()).isEqualTo(actor.toString());
    }

    private Plan plan(boolean active) {
        Plan p = new Plan();
        p.setId(planId);
        p.setName("Antigo");
        p.setActive(active);
        return p;
    }

    private static void assertCamposDoRequest(Plan p) {
        assertThat(p.getName()).isEqualTo("Pro");
        assertThat(p.getPlanType()).isEqualTo("PRO");
        assertThat(p.getBillingCycle()).isEqualTo("YEARLY");
        assertThat(p.getValue()).isEqualByComparingTo("1790.00");
        assertThat(p.getDescription()).isEqualTo("Plano anual");
    }
}
