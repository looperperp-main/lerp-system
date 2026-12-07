package com.l.erp.fiscalservice.infra.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Composição da base de IBS/CBS durante a transição.
 *
 * <p>LC 214/2025 art. 12: a base de IBS/CBS não inclui o próprio IBS/CBS/IS e, na transição,
 * exclui também ICMS, ISS, PIS e COFINS. <b>Pendente de confirmação do contador</b> — por isso o
 * default é {@code false} (base cheia, comportamento anterior; paga mais imposto, nunca menos).
 *
 * @param excluirTributosLegado liga a exclusão de ICMS/ISS/PIS/COFINS da base de IBS/CBS
 */
@ConfigurationProperties("fiscal.base-ibs-cbs")
public record BaseIbsCbsProperties(boolean excluirTributosLegado) {
}
