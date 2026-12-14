package com.l.erp.emissaofiscalservice.api.dto;

import com.l.erp.emissaofiscalservice.domain.CertificadoDigital;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CertificadoDigitalResponseDTO(
        UUID id,
        UUID emitenteId,
        String cnpjSubject,
        String nomeTitular,
        OffsetDateTime certificadoValidoAte,
        boolean ativo
) {
    public static CertificadoDigitalResponseDTO from(CertificadoDigital entidade) {
        return new CertificadoDigitalResponseDTO(
                entidade.getId(),
                entidade.getEmitenteId(),
                entidade.getCnpjSubject(),
                entidade.getNomeTitular(),
                entidade.getCertificadoValidoAte(),
                entidade.isAtivo());
    }
}
