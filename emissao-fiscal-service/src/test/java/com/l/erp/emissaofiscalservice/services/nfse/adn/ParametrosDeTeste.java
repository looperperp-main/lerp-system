package com.l.erp.emissaofiscalservice.services.nfse.adn;

import com.l.erp.emissaofiscalservice.infra.kafka.AuditProducerService;
import com.l.erp.emissaofiscalservice.repository.ParametroPlataformaRepository;
import com.l.erp.emissaofiscalservice.services.nfse.ParametrosEmissaoService;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.Mockito.mock;

/** Parâmetros sem nada gravado no banco: valem os padrões. */
final class ParametrosDeTeste {

    static ParametrosEmissaoService padrao() {
        return new ParametrosEmissaoService(mock(ParametroPlataformaRepository.class), mock(AuditProducerService.class),
                new ObjectMapper(), "1.02", "https://homologacao.exemplo/sefin", "https://producao.exemplo/sefin");
    }

    private ParametrosDeTeste() {
    }
}
