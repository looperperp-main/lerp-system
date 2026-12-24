package com.l.erp.authservice.api.dto.conta;

import java.time.Instant;

public record LoginRecenteDTO(Instant data, boolean sucesso) {
}
