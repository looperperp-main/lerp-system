package com.l.erp.emissaofiscalservice.services.nfse;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.emissaofiscalservice.api.dto.ParametrosEmissaoDTO;
import com.l.erp.emissaofiscalservice.domain.ParametroPlataforma;
import com.l.erp.emissaofiscalservice.infra.kafka.AuditProducerService;
import com.l.erp.emissaofiscalservice.repository.ParametroPlataformaRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ParametrosEmissaoServiceTest {

    private final ParametroPlataformaRepository repository = mock(ParametroPlataformaRepository.class);
    private final AuditProducerService audit = mock(AuditProducerService.class);
    private final ParametrosEmissaoService service = new ParametrosEmissaoService(
            repository, audit, new ObjectMapper(), "1.02", "https://hom.nfse.gov.br", "https://prod.nfse.gov.br");

    @Test
    void valorDoBancoVenceOPadrao() {
        assertEquals("1.02", service.versaoLeiaute());

        when(repository.findById(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE)).thenReturn(Optional.of(
                new ParametroPlataforma(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE, "1.03", null, OffsetDateTime.now())));

        assertEquals("1.03", service.versaoLeiaute());
    }

    @Test
    void salvarValidoGravaEAudita() {
        service.salvar(new ParametrosEmissaoDTO("1.03", "https://sefin.nfse.gov.br/x", "", "PRODUCAO"), UUID.randomUUID());

        verify(repository, times(3)).save(any());
        verify(audit).sendAuditEvent(any());
    }

    @Test
    void valoresInvalidosNaoGravamNada() {
        for (var dto : new ParametrosEmissaoDTO[]{
                new ParametrosEmissaoDTO("2", null, null, null),
                new ParametrosEmissaoDTO(null, "http://sefin.nfse.gov.br", null, null),
                new ParametrosEmissaoDTO(null, null, "https://nfse.gov.br.atacante.com", null),
                new ParametrosEmissaoDTO(null, null, null, "TESTE")}) {
            assertThrows(BusinessException.class, () -> service.salvar(dto, UUID.randomUUID()));
        }
        verify(repository, never()).save(any());
    }
}
