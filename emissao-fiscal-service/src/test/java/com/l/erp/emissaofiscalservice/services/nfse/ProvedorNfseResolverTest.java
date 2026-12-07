package com.l.erp.emissaofiscalservice.services.nfse;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.emissaofiscalservice.domain.CodigoProvedorNfse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProvedorNfseResolverTest {

    @Test
    void devolveOAdaptadorRegistradoParaOCodigo() {
        ProvedorNfse adn = mock(ProvedorNfse.class);
        when(adn.codigo()).thenReturn(CodigoProvedorNfse.ADN);

        assertSame(adn, new ProvedorNfseResolver(List.of(adn)).porCodigo(CodigoProvedorNfse.ADN));
    }

    @Test
    void semAdaptadorOuSemCodigoRecusaCom422() {
        var resolver = new ProvedorNfseResolver(List.of());

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
                assertThrows(BusinessException.class, () -> resolver.porCodigo(CodigoProvedorNfse.ADN)).getStatus());
        assertThrows(BusinessException.class, () -> resolver.porCodigo(null));
    }

    @Test
    void notaNovaUsaOAdnComoProvedorPadrao() {
        assertEquals(CodigoProvedorNfse.ADN, new ProvedorNfseResolver(List.of()).padrao());
    }
}
