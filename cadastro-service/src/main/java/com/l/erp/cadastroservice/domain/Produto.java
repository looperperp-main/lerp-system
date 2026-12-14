package com.l.erp.cadastroservice.domain;

import com.l.erp.cadastroservice.domain.enumerators.FinalidadeProduto;
import com.l.erp.cadastroservice.domain.enumerators.TipoProduto;
import com.l.erp.cadastroservice.repository.filter.BaseTenantEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "produto", schema = "cadastros")
public class Produto extends BaseTenantEntity {
    @Id
    @Column(name = "id", nullable = false)
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private ProdutoCategoria categoria;

    @Size(max = 80)
    @NotNull
    @Column(name = "sku", nullable = false, length = 80)
    private String sku;

    @Size(max = 80)
    @Column(name = "codigo_externo", length = 80)
    private String codigoExterno;

    @Size(max = 200)
    @NotNull
    @Column(name = "nome", nullable = false, length = 200)
    private String nome;

    @Column(name = "descricao", length = Integer.MAX_VALUE)
    private String descricao;

    @NotNull
    @ColumnDefault("'MERCADORIA'")
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 12)
    private TipoProduto tipo;

    // D6 (spec/modulos/estoque/estoque.md §12) — para que serve o produto: revenda, uso e
    // consumo interno, matéria-prima ou produto acabado de produção própria (Fase 2).
    // Default REVENDA cobre o cadastro existente (produtos hoje são todos de revenda).
    @NotNull
    @ColumnDefault("'REVENDA'")
    @Enumerated(EnumType.STRING)
    @Column(name = "finalidade", nullable = false, length = 15)
    private FinalidadeProduto finalidade;

    @Size(max = 10)
    @NotNull
    @Column(name = "unidade", nullable = false, length = 10)
    private String unidade;

    @Size(max = 10)
    @Column(name = "unidade_secundaria", length = 10)
    private String unidadeSecundaria;

    @Column(name = "fator_conversao", precision = 10, scale = 4)
    private BigDecimal fatorConversao;

    @Size(max = 10)
    @Column(name = "ncm", length = 10)
    private String ncm;

    @Size(max = 10)
    @Column(name = "codigo_servico", length = 10)
    private String codigoServico;

    // D4 (spec/modulos/o2c-vendas/o2c-vendas.md §8) — classificação tributária IBS/CBS do serviço (Anexo VIII).
    @Size(max = 10)
    @Column(name = "class_trib", length = 10)
    private String classTrib;

    // CST do IBS/CBS (NF-e grupo UB12): o motor fiscal não o resolve, então vem do cadastro.
    @Size(max = 3)
    @Column(name = "cst_ibs_cbs", length = 3)
    private String cstIbsCbs;

    // CSOSN do ICMS para emitente do Simples Nacional (NF-e); opcional, exigido na emissão quando o CRT é 1.
    @Size(max = 3)
    @Column(name = "csosn", length = 3)
    private String csosn;

    // NFS-e nacional (fatia 3.7): cTribNac de 6 dígitos (item + subitem + desdobro da LC 116), só serviço.
    @Size(max = 6)
    @Column(name = "codigo_tributacao_nacional", length = 6)
    private String codigoTributacaoNacional;

    // NFS-e nacional: NBS de 9 dígitos (cNBS da DPS). Opcional, só serviço.
    @Size(max = 9)
    @Column(name = "nbs", length = 9)
    private String nbs;

    @Size(max = 14)
    @Column(name = "ean", length = 14)
    private String ean;

    @Size(max = 10)
    @Column(name = "cest", length = 10)
    private String cest;

    @Size(max = 2)
    @Column(name = "origem", length = 2)
    private String origem;

    @Column(name = "peso_bruto", precision = 10, scale = 4)
    private BigDecimal pesoBruto;

    @Column(name = "peso_liquido", precision = 10, scale = 4)
    private BigDecimal pesoLiquido;

    @Column(name = "altura", precision = 10, scale = 4)
    private BigDecimal altura;

    @Column(name = "largura", precision = 10, scale = 4)
    private BigDecimal largura;

    @Column(name = "comprimento", precision = 10, scale = 4)
    private BigDecimal comprimento;

    @NotNull
    @ColumnDefault("true")
    @Column(name = "ativo", nullable = false)
    private Boolean ativo;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @NotNull
    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "last_updated_by")
    private UUID lastUpdatedBy;

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ProdutoEstoqueConfig> produtoEstoqueConfigs = new LinkedHashSet<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ProdutoFornecedor> produtoFornecedors = new LinkedHashSet<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ProdutoPreco> produtoPrecos = new LinkedHashSet<>();


}