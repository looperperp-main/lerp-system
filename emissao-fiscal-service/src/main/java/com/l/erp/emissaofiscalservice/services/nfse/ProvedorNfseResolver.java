package com.l.erp.emissaofiscalservice.services.nfse;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.emissaofiscalservice.domain.CodigoProvedorNfse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Escolhe o {@link ProvedorNfse}: nota nova usa o provedor padrão (ADN, sem configuração); nota
 * existente segue o provedor gravado nela.
 */
@Service
public class ProvedorNfseResolver {

    private final Map<CodigoProvedorNfse, ProvedorNfse> provedores = new EnumMap<>(CodigoProvedorNfse.class);

    public ProvedorNfseResolver(List<ProvedorNfse> adaptadores) {
        adaptadores.forEach(adaptador -> provedores.put(adaptador.codigo(), adaptador));
    }

    /** Provedor de uma nota nova. ponytail: fixo no ADN; vira configuração quando existir um segundo provedor. */
    public CodigoProvedorNfse padrao() {
        return CodigoProvedorNfse.ADN;
    }

    public ProvedorNfse porCodigo(CodigoProvedorNfse codigo) {
        ProvedorNfse provedor = codigo == null ? null : provedores.get(codigo);
        if (provedor == null) {
            throw new BusinessException(
                    Constants.EMISSAO_ERRO_NFSE_PROVEDOR_INDISPONIVEL.formatted(codigo), HttpStatus.UNPROCESSABLE_ENTITY);
        }
        return provedor;
    }
}
