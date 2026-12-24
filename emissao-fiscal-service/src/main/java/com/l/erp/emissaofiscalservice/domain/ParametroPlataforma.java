package com.l.erp.emissaofiscalservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Parâmetro global da plataforma (sem tenant): o ADN é o mesmo para todos os clientes. */
@Entity
@Table(name = "parametro_plataforma", schema = "emissao")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ParametroPlataforma {

    @Id
    private String chave;

    @Column(nullable = false)
    private String valor;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
