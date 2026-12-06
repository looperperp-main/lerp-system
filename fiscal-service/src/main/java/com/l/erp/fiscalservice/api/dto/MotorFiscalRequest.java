package com.l.erp.fiscalservice.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Entrada do motor fiscal para UMA operação (por item, não por NF — §1.4.6).
 * Campos conforme Fin.md §1.4.10.
 *
 * <p>Bean validation cobre só os campos sempre-presentes. O par ncm × codigoServico é
 * mutuamente exclusivo (produto vs serviço) e é validado no {@code MotorFiscalService}, junto
 * das demais regras fiscais, devolvendo código {@code FISCAL_*} em vez de mensagem de campo.
 */
@Getter
@Setter                 // Jackson desserializa via no-arg + setters (Jackson 3 / tools.jackson)
@Builder
@NoArgsConstructor      // exigido pelo Jackson; @Builder sozinho não deixa construtor utilizável
@AllArgsConstructor     // @Builder precisa do all-args (some ao adicionar @NoArgsConstructor)
public class MotorFiscalRequest {

    // Não é @NotBlank: quando ausente, o motor resolve via naturezaOperacao + ufOrigem/ufDestino
    // (Etapa 0, fiscal.cfop_regra) — validado manualmente no MotorFiscalService (400 explícito, não
    // genérico de bean validation) porque a obrigatoriedade é condicional, não fixa.
    private String cfop;
    // Declarada pelo chamador quando não há CFOP pronto (Constants.NATUREZA_OPERACAO_VENDA é a
    // única hoje) — mesmo padrão de "declarado, não deduzido" de cClassTrib/retenção.
    private String naturezaOperacao;
    private String ncm;                    // null para serviços
    private String codigoServico;          // código LC 116 — null para produtos
    // Classificação tributária IBS/CBS do serviço (Anexo VIII). @JsonProperty porque o getter
    // Lombok é getCClassTrib() e o Jackson batizaria o campo de 'cclassTrib' — o nome no JSON
    // tem que ser o mesmo da tag do XML da NFS-e.
    @JsonProperty("cClassTrib")
    private String cClassTrib;             // obrigatório quando codigoServico vem preenchido
    private String ibgeDestino;            // município do destinatário
    private String ibgeLocalPrestacao;     // apenas para serviços (NFS-e)
    @NotNull
    @Positive
    private BigDecimal valorOperacao;
    // Componentes da base (LC 214 art. 12, §2º) — todos OPCIONAIS: quem não manda continua tendo
    // o valor da operação como base. Frete, seguro e acessórias ENTRAM na base; desconto
    // incondicional SAI. Ficam separados porque a NF-e exige os campos individualizados e porque
    // sem eles a memória de cálculo não é auditável até a origem.
    @PositiveOrZero
    private BigDecimal valorDesconto;      // apenas desconto INCONDICIONAL (condicional não reduz base)
    @PositiveOrZero
    private BigDecimal valorFrete;
    @PositiveOrZero
    private BigDecimal valorSeguro;
    @PositiveOrZero
    private BigDecimal valorOutrasDespesas;
    @NotNull
    private LocalDate dataCompetencia;
    @NotBlank
    private String regimeEmpresa;          // regime do emitente (ver Constants.REGIME_*)
    private String origemProduto;          // 'NACIONAL' | 'ESTRANGEIRO' | 'ZFM'
    private Boolean splitPaymentAplicavel; // da condicao_pagamento
    private String tipoDocumento;          // 'NFe' | 'NFCe' | 'NFSe' | 'CTe'
    // UF de origem/destino (fatia 3c) — só obrigatórias quando há ICMS remanescente na transição
    // (pctRemanescente > 0); em produto, alimentam TabelaFiscal.aliquotaIcms.
    private String ufOrigem;
    private String ufDestino;
    // DIFAL/FCP (issue #103, EC 87/2015) — nomes da NF-e, declarados pelo chamador. Obrigatórios
    // em saída de produto interestadual (validado no MotorFiscalService, mesmo padrão condicional
    // de cfop/naturezaOperacao acima): sem eles não dá pra distinguir "sem DIFAL" de "esqueceram".
    private String indFinal;   // "0" normal | "1" consumidor final
    private String indIEDest; // "1" contribuinte | "2" contribuinte isento | "9" não contribuinte
    // PIS/COFINS monofásico ou alíquota zero (Lei 10.147/2000 etc.): o motor não tem a lista de NCMs,
    // então é declarado pelo chamador. true ⇒ PIS/COFINS saem null (a emissão bloqueia em vez de
    // destacar 3,65% onde não cabe). Ausente/false ⇒ assume regime cumulativo básico.
    private Boolean pisCofinsRegimeEspecial;
    // Retenção na fonte (fatia 3e, declarada pelo chamador — mesmo padrão de cClassTrib): o motor
    // calcula os VALORES retidos, nunca decide sozinho se uma operação sofre retenção.
    private Boolean issRetidoNaFonte;
    private Boolean reterIrrf;
    private Boolean reterCsrf;
    private Boolean reterInss;
    // Soma do que já foi pago ao MESMO prestador na competência (antes desta operação) — só o
    // IRRF acumula por mês (piso de dispensa é sobre o total, não por nota isolada; CSRF/INSS
    // ficam por operação nesta fatia).
    @PositiveOrZero
    private BigDecimal valorAcumuladoMesIrrf;
    // Crédito de entrada (item 4, Fin.md §1.4.3) — só relevante quando o CFOP é de ENTRADA;
    // declarado pelo chamador (mesmo padrão de cClassTrib/retenção), o motor não deduz intenção.
    private Boolean usoConsumoPessoal;     // veda o crédito integralmente
    @PositiveOrZero
    private BigDecimal percentualSaidaDesonerada; // 0-100: parcela da entrada destinada a saída
                                                   // desonerada — credita só o complemento
    // Art. 57 §7º da LC 214/2025 (incluído pela LC 227/2026) — só do lado da SAÍDA: revenda de um
    // bem que não gerou crédito na entrada (uso e consumo pessoal) pode excluir da base o valor de
    // aquisição, até o limite do valor da venda. Declarado pelo chamador (AR/O2C, que sabe se
    // aquele bem específico gerou crédito no item 4) — o motor não deduz isso sozinho.
    private Boolean bemSemCreditoNaEntrada;
    @PositiveOrZero
    private BigDecimal valorAquisicaoSemCredito;

    // Validação de forma (não de negócio): cfop OU naturezaOperacao tem que vir preenchido, senão
    // não há nada pra resolver o CFOP — 400 de bean validation aqui, antes de chegar no
    // MotorFiscalService (mesma camada de @NotBlank, só que cross-field).
    @AssertTrue(message = "cfop ou naturezaOperacao é obrigatório")
    public boolean isCfopOuNaturezaOperacaoPresente() {
        return (cfop != null && !cfop.isBlank()) || (naturezaOperacao != null && !naturezaOperacao.isBlank());
    }
}