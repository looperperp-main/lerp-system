package com.l.erp.cadastroservice.api.dto;

import com.l.erp.cadastroservice.domain.enumerators.FinalidadeProduto;
import com.l.erp.cadastroservice.domain.enumerators.TipoProduto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProdutoDTO(
        UUID id,
        Long tenantId,
        UUID categoriaId,

        @NotBlank(message = "O SKU é obrigatório")
        @Size(max = 80)
        String sku,

        @Size(max = 80)
        String codigoExterno,

        @NotBlank(message = "O nome é obrigatório")
        @Size(max = 200)
        String nome,

        String descricao,

        // Nulo = MERCADORIA (default aplicado no ProdutoService, compatível com clientes
        // que ainda não enviam o campo).
        TipoProduto tipo,

        // D6 (spec/modulos/estoque/estoque.md §12). Nulo = REVENDA (default aplicado no
        // ProdutoService, compatível com clientes que ainda não enviam o campo).
        FinalidadeProduto finalidade,

        @NotBlank
        @Size(max = 10)
        String unidade,

        @Size(max = 10)
        String unidadeSecundaria,

        BigDecimal fatorConversao,

        @Size(max = 10)
        String ncm,

        @Size(max = 10)
        String codigoServico,

        // D4 (spec/modulos/o2c-vendas/o2c-vendas.md §8) — classificação tributária IBS/CBS do serviço (Anexo VIII);
        // obrigatório quando tipo=SERVICO (validado em ProdutoService.validarTipo).
        @Size(max = 10)
        String classTrib,

        // CST do IBS/CBS; obrigatório para SERVICO e para MERCADORIA fora do Simples Nacional
        // (validado em ProdutoService.validarTipo, que lê o CRT do estabelecimento próprio).
        @Size(max = 3)
        String cstIbsCbs,

        // CSOSN (Simples Nacional, 3 dígitos); obrigatório p/ MERCADORIA se o emitente é do Simples,
        // opcional nos demais casos (validado em ProdutoService.validarTipo).
        @Size(max = 3)
        String csosn,

        // NFS-e nacional: cTribNac (6 dígitos); obrigatório quando tipo=SERVICO (validado em ProdutoService).
        @Size(max = 6)
        String codigoTributacaoNacional,

        // NFS-e nacional: NBS (9 dígitos, cNBS da DPS); opcional, validado em ProdutoService.
        @Size(max = 9)
        String nbs,

        @Size(max = 14)
        String ean,

        @Size(max = 10)
        String cest,

        @Size(max = 2)
        String origem,

        BigDecimal pesoBruto,
        BigDecimal pesoLiquido,
        BigDecimal altura,
        BigDecimal largura,
        BigDecimal comprimento,

        @NotNull
        Boolean ativo,

        Instant createdAt,
        Instant updatedAt,
        UUID createdBy,
        UUID lastUpdatedBy,

        // Relacionamentos aninhados (podem vir na criação/atualização)
        List<ProdutoPrecoDTO> precos,
        List<ProdutoFornecedorDTO> fornecedores,
        List<ProdutoEstoqueConfigDTO> estoqueConfigs
) {}
