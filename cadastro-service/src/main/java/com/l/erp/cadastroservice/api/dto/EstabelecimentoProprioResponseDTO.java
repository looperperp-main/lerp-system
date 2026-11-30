package com.l.erp.cadastroservice.api.dto;

import com.l.erp.cadastroservice.domain.enumerators.CodigoRegimeTributario;

import java.util.UUID;

/**
 * Resposta mínima de GET /api/v1/estabelecimentos/proprio — só o necessário pro
 * operacoes-service buscar o endereço fiscal da pessoa emitente (Fase 6,
 * spec/estabelecimentos-filiais.md §6.1). {@code crt} deixa o front (cadastro de produto)
 * saber o regime do emitente sem outra chamada.
 */
public record EstabelecimentoProprioResponseDTO(UUID pessoaId, CodigoRegimeTributario crt) {
}
