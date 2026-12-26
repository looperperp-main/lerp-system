package com.l.erp.billingservice.services;

import com.l.erp.billingservice.api.dto.ComissaoItemDTO;
import com.l.erp.billingservice.api.dto.CommissionSummaryDTO;
import com.l.erp.billingservice.api.dto.ExtratoComissoesDTO;
import com.l.erp.billingservice.domain.Commission;
import com.l.erp.billingservice.domain.Subscription;
import com.l.erp.billingservice.repository.CommissionRepository;
import com.l.erp.billingservice.services.payout.CommissionPayoutService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommissionServiceTest {

    @Mock CommissionRepository commissionRepository;
    @Mock CommissionPayoutService payoutService;

    CommissionService service;

    private final UUID partnerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        // "self" é o proxy transacional em produção; aqui basta outra instância sobre os mesmos mocks
        CommissionService self = new CommissionService(commissionRepository, payoutService, null);
        service = new CommissionService(commissionRepository, payoutService, self);
    }

    @Test
    void processarRepasses_usaOPeriodoAtual() {
        service.processarRepasses();

        verify(payoutService).processPayouts(YearMonth.now());
    }

    @Test
    void listAll_devolveAPaginaDoRepositorio() {
        Page<Commission> page = new PageImpl<>(List.of(new Commission()));
        when(commissionRepository.findAll(Pageable.unpaged())).thenReturn(page);

        assertThat(service.listAll(Pageable.unpaged())).isSameAs(page);
    }

    @Test
    void getSummary_separaPagoDoQueFaltaPagar() {
        UUID soPago = UUID.randomUUID();
        when(commissionRepository.summarizeByPeriod("2026-06")).thenReturn(List.of(
                new Object[]{partnerId, "PENDENTE", new BigDecimal("10.00")},
                new Object[]{partnerId, "EM_TRANSFERENCIA", new BigDecimal("5.00")},
                new Object[]{partnerId, "PAGO", new BigDecimal("3.00")},
                new Object[]{soPago, "PAGO", new BigDecimal("7.00")}));

        CommissionSummaryDTO resumo = service.getSummary("2026-06");

        assertThat(resumo.competencia()).isEqualTo("2026-06");
        assertThat(resumo.totalPendente()).isEqualByComparingTo("15.00");
        assertThat(resumo.totalPago()).isEqualByComparingTo("10.00");
        assertThat(resumo.parceirosAPagar()).isEqualTo(1);
        assertThat(resumo.porParceiro()).containsExactly(
                new CommissionSummaryDTO.PorParceiro(partnerId, new BigDecimal("15.00"), new BigDecimal("3.00")),
                new CommissionSummaryDTO.PorParceiro(soPago, BigDecimal.ZERO, new BigDecimal("7.00")));
    }

    @Test
    void getSummary_semCompetencia_usaOMesAtual() {
        String mesAtual = YearMonth.now().toString();
        when(commissionRepository.summarizeByPeriod(mesAtual)).thenReturn(List.of());

        assertThat(service.getSummary(null).competencia()).isEqualTo(mesAtual);
        assertThat(service.getSummary(" ").competencia()).isEqualTo(mesAtual);
    }

    @Test
    void totaisDoParceiro_vemDoRepositorio() {
        when(commissionRepository.sumPendenteByPartner(partnerId)).thenReturn(new BigDecimal("12.00"));
        when(commissionRepository.sumPagoByPartner(partnerId)).thenReturn(new BigDecimal("34.00"));

        assertThat(service.getComissaoMesAtual(partnerId)).isEqualByComparingTo("12.00");
        assertThat(service.getTotalPago(partnerId)).isEqualByComparingTo("34.00");
    }

    @Test
    void getExtrato_montaHistoricoEUltimoRepasse() {
        OffsetDateTime agora = OffsetDateTime.now();
        Commission antiga = commission("17.90", new BigDecimal("179.00"), "PAGO", "2026-04", agora.minusDays(60));
        Commission recente = commission("20.00", BigDecimal.ZERO, "PAGO", "2026-05", agora.minusDays(30));
        Commission pagoSemData = commission("1.00", null, "PAGO", "2026-03", null);
        Commission pendente = commission("2.00", null, "PENDENTE", "2026-06", agora);
        when(commissionRepository.findByPartnerIdOrderByCalculatedAtDesc(partnerId))
                .thenReturn(List.of(antiga, recente, pagoSemData, pendente));
        when(commissionRepository.sumPendenteByPartner(partnerId)).thenReturn(new BigDecimal("2.00"));
        when(commissionRepository.sumPagoByPartner(partnerId)).thenReturn(new BigDecimal("38.90"));

        ExtratoComissoesDTO extrato = service.getExtrato(partnerId);

        assertThat(extrato.comissaoMesAtual()).isEqualByComparingTo("2.00");
        assertThat(extrato.totalPago()).isEqualByComparingTo("38.90");
        assertThat(extrato.ultimoRepasseValor()).isEqualByComparingTo("20.00");
        assertThat(extrato.ultimoRepassePeriodo()).isEqualTo("2026-05");
        assertThat(extrato.ultimoRepassePagoEm()).isEqualTo(recente.getPaidAt());
        assertThat(extrato.historico()).extracting(ComissaoItemDTO::percentual)
                .containsExactly(new BigDecimal("10.0"), null, null, null);
        assertThat(extrato.historico()).extracting(ComissaoItemDTO::plano).containsOnly("BASIC");

        LocalDate hoje = LocalDate.now();
        LocalDate proximoDia2 = hoje.getDayOfMonth() <= 2 ? hoje.withDayOfMonth(2) : hoje.plusMonths(1).withDayOfMonth(2);
        assertThat(extrato.diasParaRepasse()).isEqualTo((int) ChronoUnit.DAYS.between(hoje, proximoDia2));
    }

    @Test
    void getExtrato_semComissoes_devolveZeros() {
        when(commissionRepository.findByPartnerIdOrderByCalculatedAtDesc(partnerId)).thenReturn(List.of());

        ExtratoComissoesDTO extrato = service.getExtrato(partnerId);

        assertThat(extrato.comissaoMesAtual()).isEqualByComparingTo("0");
        assertThat(extrato.totalPago()).isEqualByComparingTo("0");
        assertThat(extrato.ultimoRepasseValor()).isNull();
        assertThat(extrato.ultimoRepassePeriodo()).isNull();
        assertThat(extrato.ultimoRepassePagoEm()).isNull();
        assertThat(extrato.historico()).isEmpty();
    }

    private Commission commission(String amount, BigDecimal base, String status, String period, OffsetDateTime paidAt) {
        Subscription sub = new Subscription();
        sub.setPlanType("BASIC");
        Commission c = new Commission();
        c.setSubscription(sub);
        c.setAmount(new BigDecimal(amount));
        c.setBaseValue(base);
        c.setStatus(status);
        c.setPeriod(period);
        c.setPaidAt(paidAt);
        return c;
    }
}
