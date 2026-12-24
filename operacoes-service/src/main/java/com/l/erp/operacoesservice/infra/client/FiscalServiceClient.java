package com.l.erp.operacoesservice.infra.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.operacoesservice.domain.vendas.PedidoItem;
import com.l.erp.operacoesservice.domain.vendas.enumerators.TipoItemPedido;
import lombok.Builder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Client HTTP pro fiscal-service via Eureka (D4, spec/modulos/o2c-vendas/o2c-vendas.md §8): calcula IBS/CBS/IS/ISS
 * de saída por item do pedido no momento do faturamento (POST /fiscal/calcular).
 *
 * Mercadoria não manda cfop pronto: manda naturezaOperacao=VENDA e deixa o fiscal-service resolver
 * o CFOP real por UF (fiscal.cfop_regra, Etapa 0 — spec/modulos/emissao-fiscal/emissao-fiscal.md
 * §11), corrigindo o '5102' fixo que antes saía errado em toda venda interestadual. Serviço
 * continua com cfop fixo (Constants.PEDIDO_FISCAL_CFOP_SERVICO_DEFAULT): NFS-e não tem CFOP no
 * XML, o valor só serve de sinal interno de SAÍDA para o motor — não precisa de resolução real.
 *
 * regimeEmpresa vem do CRT do estabelecimento "próprio" do tenant ({@link #regimeDoMotor}).
 * ponytail: o CRT não distingue Lucro Presumido de Lucro Real — REGIME_NORMAL (e SIMPLES_EXCESSO,
 * que apura IBS/CBS por fora do Simples) caem em LUCRO_PRESUMIDO; sobe pra dado real se o
 * cadastro do estabelecimento passar a modelar o regime de apuração. ufOrigem (Fase 6,
 * spec/estabelecimentos-filiais.md §6.1) vem do endereço fiscal do mesmo estabelecimento.
 * cClassTrib (Produto) e UF/IBGE de destino (Endereco do cliente) já vêm de dado real desde P1/P2.
 *
 * <p>indFinal/indIEDest (issue #103, DIFAL/FCP) vêm do indicador de IE do cliente: não contribuinte (9)
 * é consumidor final, como na emissão da NF-e. No Simples Nacional segue o par fixo de contribuinte (sem
 * DIFAL): o motor não distingue o regime, e o optante não recolhe o DIFAL da EC 87/2015 (STF, ADI 5464).
 */
@Component
public class FiscalServiceClient {

    private final RestClient restClient;

    public FiscalServiceClient(@LoadBalanced RestClient.Builder restClientBuilder,
                                @Value("${fiscal-service.url}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    /** Motivo que o fiscal-service devolveu no corpo (StandardError.message); fallback genérico se vier vazio. */
    private static String detalheDoErro(HttpClientErrorException e) {
        try {
            Map<?, ?> corpo = e.getResponseBodyAs(Map.class);
            Object mensagem = corpo != null ? corpo.get("message") : null;
            if (mensagem != null && !mensagem.toString().isBlank()) {
                return Constants.FISCAL_MENSAGENS_AMIGAVEIS.getOrDefault(mensagem.toString(), mensagem.toString());
            }
        } catch (RuntimeException ignorada) {
            // corpo fora do padrão: cai no texto genérico
        }
        return Constants.PEDIDO_FISCAL_CALCULO_REJEITADO_SEM_DETALHE;
    }

    public ResultadoFiscalItem calcularItem(PedidoItem item, CadastroServiceClient.ProdutoRef produto,
                                             LocalDate dataCompetencia, Long tenantId,
                                             CadastroServiceClient.EnderecoFiscalRef endereco, String ufOrigem,
                                             String crt, String indIEDest) {
        boolean servico = item.getTipoItem() == TipoItemPedido.SERVICO;
        String ibge = endereco != null ? endereco.ibgeCodigo() : null;
        String uf = endereco != null ? endereco.uf() : null;
        boolean naoContribuinte = Constants.FISCAL_IND_IE_DEST_NAO_CONTRIBUINTE.equals(indIEDest)
                && !Constants.REGIME_SIMPLES_NACIONAL.equals(regimeDoMotor(crt));
        MotorFiscalRequestLocal req = new MotorFiscalRequestLocal(
                servico ? Constants.PEDIDO_FISCAL_CFOP_SERVICO_DEFAULT : null,
                servico ? null : Constants.NATUREZA_OPERACAO_VENDA,
                servico ? null : produto.ncm(),
                servico ? produto.codigoServico() : null,
                // Mercadoria também declara o cClassTrib: o motor o usa sobre o NCM e o devolve no snapshot.
                produto.classTrib(),
                // ponytail: local da prestação = endereço do cliente (não há campo dedicado de
                // "local da prestação" no pedido); sobe pra dado real se serviço prestado alhures.
                servico ? null : ibge,
                servico ? ibge : null,
                item.getValorTotal(),
                dataCompetencia,
                regimeDoMotor(crt),
                servico ? "NFSe" : "NFe",
                uf,
                ufOrigem,
                naoContribuinte ? Constants.FISCAL_IND_FINAL_CONSUMIDOR_FINAL : Constants.FISCAL_IND_FINAL_NORMAL,
                naoContribuinte ? Constants.FISCAL_IND_IE_DEST_NAO_CONTRIBUINTE : Constants.FISCAL_IND_IE_DEST_CONTRIBUINTE);
        try {
            OperacaoFiscalResultado resultado = restClient.post()
                    .uri("/fiscal/calcular")
                    .headers(headers -> headers.add(Constants.HEADER_TENANT_ID, String.valueOf(tenantId)))
                    .body(req)
                    .retrieve()
                    .body(OperacaoFiscalResultado.class);
            return ResultadoFiscalItem.from(resultado);
        } catch (HttpClientErrorException e) {
            String nomeProduto = produto != null && produto.nome() != null ? produto.nome() : item.getProdutoId().toString();
            throw new BusinessException(
                    String.format(Constants.PEDIDO_FISCAL_CALCULO_REJEITADO, nomeProduto, detalheDoErro(e)),
                    HttpStatus.BAD_REQUEST);
        } catch (HttpServerErrorException e) {
            throw new BusinessException(Constants.FISCAL_SERVICE_INDISPONIVEL, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * CRT do cadastro (nome do enum) → regime que o fiscal-service entende. SIMPLES_NACIONAL e MEI
     * têm o mesmo nome nos dois lados (Constants.REGIME_*); o resto (inclusive CRT ausente) vai pro
     * LUCRO_PRESUMIDO, o default de antes — o mais conservador (tributa cheio).
     */
    public static String regimeDoMotor(String crt) {
        if (Constants.REGIME_SIMPLES_NACIONAL.equals(crt) || Constants.REGIME_MEI.equals(crt)) {
            return crt;
        }
        return Constants.REGIME_LUCRO_PRESUMIDO;
    }

    private record MotorFiscalRequestLocal(String cfop, String naturezaOperacao, String ncm, String codigoServico,
                                            String cClassTrib, String ibgeDestino, String ibgeLocalPrestacao,
                                            BigDecimal valorOperacao, LocalDate dataCompetencia,
                                            String regimeEmpresa, String tipoDocumento, String ufDestino,
                                            String ufOrigem, String indFinal, String indIEDest) {
    }

    /**
     * Espelha {@code OperacaoFiscalDTO} (fiscal-service) campo a campo — deixou de truncar em 8
     * valores (spec/modulos/emissao-fiscal/emissao-fiscal.md §3 item 11, opção b): é este resultado,
     * sem recálculo, que alimenta {@code PedidoItemFiscalSnapshot} no faturamento.
     * {@code @JsonIgnoreProperties(ignoreUnknown = true)} cobre só {@code memoriaCalculo} (lista de
     * auditoria, não consumida pelo snapshot).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record OperacaoFiscalResultado(String cfop, BigDecimal baseCalculo, BigDecimal valorIs, BigDecimal valorIbsEstadual,
                                            BigDecimal valorIbsMunicipal, BigDecimal valorIbs, BigDecimal valorCbs,
                                            BigDecimal valorSplitIbs, BigDecimal valorSplitCbs, BigDecimal valorIcms,
                                            BigDecimal valorIss, BigDecimal valorIssRetido, BigDecimal valorIrrf,
                                            BigDecimal valorCsrf, BigDecimal valorInss, BigDecimal valorCreditoIbs,
                                            BigDecimal valorCreditoCbs, String regimeAplicado, String cClassTrib,
                                            BigDecimal percentualIbsUf, BigDecimal percentualIbsMunicipal,
                                            BigDecimal percentualCbs, BigDecimal percentualReducaoAplicado,
                                            String cst, String cstIcms, String csosn,
                                            BigDecimal percentualIcmsNominal, BigDecimal percentualReducaoBaseIcms,
                                            String modalidadeBaseCalculoIcms, BigDecimal percentualFcp,
                                            BigDecimal valorFcp, BigDecimal percentualIcmsInterestadual,
                                            BigDecimal baseCalculoUfDestino, BigDecimal baseCalculoFcpUfDestino,
                                            BigDecimal percentualIcmsUfDestino, BigDecimal percentualFcpUfDestino,
                                            BigDecimal percentualPartilhaDestino, BigDecimal valorIcmsUfDestino,
                                            BigDecimal valorFcpUfDestino, BigDecimal valorIcmsUfRemetente,
                                            String cstPisCofins, BigDecimal baseCalculoPisCofins,
                                            BigDecimal percentualPis, BigDecimal valorPis,
                                            BigDecimal percentualCofins, BigDecimal valorCofins) {
    }

    @Builder
    public record ResultadoFiscalItem(String cfop, BigDecimal baseCalculo,BigDecimal valorIs, BigDecimal valorIbsEstadual,
                                       BigDecimal valorIbsMunicipal, BigDecimal valorIbs, BigDecimal valorCbs,
                                       BigDecimal valorSplitIbs, BigDecimal valorSplitCbs, BigDecimal valorIcms,
                                       BigDecimal valorIss, BigDecimal valorIssRetido, BigDecimal valorIrrf,
                                       BigDecimal valorCsrf, BigDecimal valorInss, BigDecimal valorCreditoIbs,
                                       BigDecimal valorCreditoCbs, String regimeAplicado, String cClassTrib,
                                       BigDecimal percentualIbsUf, BigDecimal percentualIbsMunicipal,
                                       BigDecimal percentualCbs, BigDecimal percentualReducaoAplicado,
                                       String cst, String cstIcms, String csosn,
                                       BigDecimal percentualIcmsNominal, BigDecimal percentualReducaoBaseIcms,
                                       String modalidadeBaseCalculoIcms, BigDecimal percentualFcp,
                                       BigDecimal valorFcp, BigDecimal percentualIcmsInterestadual,
                                       BigDecimal baseCalculoUfDestino, BigDecimal baseCalculoFcpUfDestino,
                                       BigDecimal percentualIcmsUfDestino, BigDecimal percentualFcpUfDestino,
                                       BigDecimal percentualPartilhaDestino, BigDecimal valorIcmsUfDestino,
                                       BigDecimal valorFcpUfDestino, BigDecimal valorIcmsUfRemetente,
                                       String cstPisCofins, BigDecimal baseCalculoPisCofins,
                                       BigDecimal percentualPis, BigDecimal valorPis,
                                       BigDecimal percentualCofins, BigDecimal valorCofins) {
        private static BigDecimal ou0(BigDecimal v) {
            return v != null ? v : BigDecimal.ZERO;
        }

        public BigDecimal valorIbs() {
            return ou0(valorIbs);
        }

        public BigDecimal valorCbs() {
            return ou0(valorCbs);
        }

        public BigDecimal valorIs() {
            return ou0(valorIs);
        }

        public BigDecimal valorIss() {
            return ou0(valorIss);
        }

        public BigDecimal valorRetencoes() {
            return ou0(valorIssRetido).add(ou0(valorIrrf)).add(ou0(valorCsrf)).add(ou0(valorInss));
        }

        static ResultadoFiscalItem from(OperacaoFiscalResultado r) {
            if (r == null) {
                return ResultadoFiscalItem.builder().build();
            }
            return ResultadoFiscalItem.builder()
                    .cfop(r.cfop()).baseCalculo(r.baseCalculo()).valorIs(r.valorIs()).valorIbsEstadual(r.valorIbsEstadual())
                    .valorIbsMunicipal(r.valorIbsMunicipal()).valorIbs(r.valorIbs()).valorCbs(r.valorCbs())
                    .valorSplitIbs(r.valorSplitIbs()).valorSplitCbs(r.valorSplitCbs()).valorIcms(r.valorIcms())
                    .valorIss(r.valorIss()).valorIssRetido(r.valorIssRetido()).valorIrrf(r.valorIrrf())
                    .valorCsrf(r.valorCsrf()).valorInss(r.valorInss()).valorCreditoIbs(r.valorCreditoIbs())
                    .valorCreditoCbs(r.valorCreditoCbs()).regimeAplicado(r.regimeAplicado())
                    .cClassTrib(r.cClassTrib()).percentualIbsUf(r.percentualIbsUf())
                    .percentualIbsMunicipal(r.percentualIbsMunicipal()).percentualCbs(r.percentualCbs())
                    .percentualReducaoAplicado(r.percentualReducaoAplicado()).cst(r.cst()).cstIcms(r.cstIcms())
                    .csosn(r.csosn()).percentualIcmsNominal(r.percentualIcmsNominal())
                    .percentualReducaoBaseIcms(r.percentualReducaoBaseIcms())
                    .modalidadeBaseCalculoIcms(r.modalidadeBaseCalculoIcms()).percentualFcp(r.percentualFcp())
                    .valorFcp(r.valorFcp()).percentualIcmsInterestadual(r.percentualIcmsInterestadual())
                    .baseCalculoUfDestino(r.baseCalculoUfDestino()).baseCalculoFcpUfDestino(r.baseCalculoFcpUfDestino())
                    .percentualIcmsUfDestino(r.percentualIcmsUfDestino()).percentualFcpUfDestino(r.percentualFcpUfDestino())
                    .percentualPartilhaDestino(r.percentualPartilhaDestino()).valorIcmsUfDestino(r.valorIcmsUfDestino())
                    .valorFcpUfDestino(r.valorFcpUfDestino()).valorIcmsUfRemetente(r.valorIcmsUfRemetente())
                    .cstPisCofins(r.cstPisCofins()).baseCalculoPisCofins(r.baseCalculoPisCofins())
                    .percentualPis(r.percentualPis()).valorPis(r.valorPis())
                    .percentualCofins(r.percentualCofins()).valorCofins(r.valorCofins())
                    .build();
        }
    }
}
