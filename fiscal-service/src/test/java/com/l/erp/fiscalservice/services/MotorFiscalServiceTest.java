package com.l.erp.fiscalservice.services;

import com.l.erp.common.util.Constants;
import com.l.erp.fiscalservice.api.dto.MotorFiscalRequest;
import com.l.erp.fiscalservice.api.dto.OperacaoFiscalDTO;
import com.l.erp.fiscalservice.exception.FiscalException;
import com.l.erp.fiscalservice.api.dto.DocumentoFiscalDTO;
import com.l.erp.fiscalservice.api.dto.DocumentoFiscalRequest;
import com.l.erp.fiscalservice.infra.config.BaseIbsCbsProperties;
import com.l.erp.fiscalservice.infra.config.SplitPaymentProperties;
import com.l.erp.fiscalservice.services.fiscal.TabelaFiscalFake;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Oráculo: exemplos numéricos do Fin.md §1.4.8 (SP/município 3550308, 2033,
 * IBS estadual 16,00% + municipal 2,50%, CBS Lucro Real 8,50%).
 *
 * <p>O ano é 2033 (REGIME PERMANENTE), não 2027: a alíquota real de 2027 é 0,05% + 0,05% de IBS
 * e 8,4% de CBS (portal do piloto CBS), simbólica de propósito, e tributo de 0,10 não exercita
 * arredondamento nem redução. Os 16,00/2,50/8,50 são as alíquotas de referência REAIS de 2033.
 * Sem contexto Spring — cálculo puro e determinístico.
 */
class MotorFiscalServiceTest {

    private static final String SP = "3550308";
    /** Rio: no fake só existe pela linha de REFERÊNCIA — é o caso H3 (aviso sem mudar o número). */
    private static final String RJ = "3304557";
    private static final String TENANT_PILOTO = "tenant-piloto";
    private static final LocalDate COMP = LocalDate.of(2033, 3, 15);

    /** Default do produto: split desligado. */
    private final MotorFiscalService motor = motorCom(new SplitPaymentProperties(false, Set.of()));

    private static MotorFiscalService motorCom(SplitPaymentProperties split) {
        return new MotorFiscalService(new TabelaFiscalFake(), split, new BaseIbsCbsProperties(false));
    }

    private static MotorFiscalService motorComBaseSemLegado() {
        return new MotorFiscalService(new TabelaFiscalFake(), new SplitPaymentProperties(false, Set.of()),
                new BaseIbsCbsProperties(true));
    }

    /** BigDecimal por valor numérico (ignora escala): 21.14 == 21.140. */
    private static void assertValor(String esperado, BigDecimal atual) {
        assertEquals(0, new BigDecimal(esperado).compareTo(atual),
                () -> "esperado " + esperado + " mas foi " + atual);
    }

    @Test
    void ex1_produtoPadrao_notebook() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("0", r.getValorIs());
        assertValor("1600.00", r.getValorIbsEstadual());
        assertValor("250.00", r.getValorIbsMunicipal());
        assertValor("1850.00", r.getValorIbs());
        assertValor("850.00", r.getValorCbs());

        // Etapa 0 (contrato XML-ready) — PADRAO: sem redução, sem cClassTrib (é produto).
        assertNull(r.getCClassTrib());
        assertValor("16.00", r.getPercentualIbsUf());
        assertValor("2.50", r.getPercentualIbsMunicipal());
        assertValor("8.50", r.getPercentualCbs());
        assertValor("0", r.getPercentualReducaoAplicado());
    }

    @Test
    void ex2_cestaBasica_arroz_zeraTudo() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("10063021").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("0", r.getValorIbs());
        assertValor("0", r.getValorCbs());
        assertValor("0", r.getValorIs());
        assertValor("500", r.getBaseCalculo());
    }

    /**
     * Conflito entre anexos (princípio da especialidade): o NCM 21069090 está em dois anexos —
     * Anexo I (100%, fórmula infantil) e Anexo VI (60%, demais preparações). Sem declaração vale a
     * retaguarda de 60%; declarando o cClassTrib do Anexo I, o contribuinte afirma que o produto
     * atende à descrição e leva a alíquota zero. Os dois no mesmo teste porque o que importa é a
     * diferença entre eles.
     */
    @Test
    void conflitoEntreAnexos_cClassTribDeclaradoVenceNcm() {
        MotorFiscalRequest.MotorFiscalRequestBuilder base = MotorFiscalRequest.builder()
                .cfop("5102").ncm("21069090").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL);

        // Sem cClassTrib: retaguarda do NCM, 60% de redução (IBS 18,50% → 7,40%; CBS 8,50% → 3,40%).
        OperacaoFiscalDTO retaguarda = motor.calcular(base.build(), null);
        assertEquals("ANEXO_VI_60", retaguarda.getRegimeAplicado());
        assertValor("74.00", retaguarda.getValorIbs());
        assertValor("34.00", retaguarda.getValorCbs());

        // Com o cClassTrib do Anexo I declarado: vence o NCM e zera.
        OperacaoFiscalDTO declarado = motor.calcular(base.cClassTrib("200001").build(), null);
        assertEquals("ANEXO_I_ZERO", declarado.getRegimeAplicado());
        assertValor("0", declarado.getValorIbs());
        assertValor("0", declarado.getValorCbs());
        assertTrue(declarado.getMemoriaCalculo().contains(
                Constants.FISCAL_MEMORIA_CCLASSTRIB_VENCE_NCM
                        .formatted("ANEXO_I_ZERO", "200001", "21069090")));
    }

    /** cClassTrib declarado em produto mas sem linha na tabela: não vira PADRAO, cai no NCM. */
    @Test
    void conflitoEntreAnexos_cClassTribSemLinha_caiNoNcm() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("21069090").ibgeDestino(SP).cClassTrib("999999")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertEquals("ANEXO_VI_60", r.getRegimeAplicado());
        assertValor("74.00", r.getValorIbs());
    }

    @Test
    void ex3_cigarro_fabricante_1aEtapa_comIS() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("24022000").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("150.00", r.getValorIs());
        assertValor("250", r.getBaseCalculo());        // 100 + IS integra a base
        assertValor("46.25", r.getValorIbs());         // 40.00 + 6.25
        assertValor("21.25", r.getValorCbs());
    }

    @Test
    void ex3b_cigarro_distribuidor_foraDa1aEtapa_zera() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("24022000").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("0", r.getValorIbs());
        assertValor("0", r.getValorCbs());
        assertValor("0", r.getValorIs());
    }

    @Test
    void ex4_servico_saude_reducao60() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("4.01").cClassTrib("200029").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("300")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("300", r.getBaseCalculo());
        assertValor("19.20", r.getValorIbsEstadual());  // 300 * (16.00% * 0.4)
        assertValor("3.00", r.getValorIbsMunicipal());   // 300 * (2.50% * 0.4)
        assertValor("22.20", r.getValorIbs());
        assertValor("10.20", r.getValorCbs());           // 300 * (8.50% * 0.4)
        assertEquals("ANEXO_III_60", r.getRegimeAplicado());

        // Etapa 0 — redução de 60% já refletida nos percentuais efetivos.
        assertEquals("200029", r.getCClassTrib());
        assertValor("6.40", r.getPercentualIbsUf());       // 16.00% * 0.4
        assertValor("1.00", r.getPercentualIbsMunicipal()); // 2.50% * 0.4
        assertValor("3.40", r.getPercentualCbs());          // 8.50% * 0.4
        assertValor("60", r.getPercentualReducaoAplicado());
    }

    /**
     * D3 do spec/fiscal/casos-teste-motor-fiscal.md — cClassTrib 000001 (tributação integral): par admitido
     * pelo Anexo VIII e COM linha em regime_cclasstrib (redução 0), então sai INTEGRAL com alíquota
     * cheia. Guarda a diferença entre "integral por classificação" e PADRAO (cClassTrib sem linha).
     */
    @Test
    void ex5_servico_cclassTribIntegral_semReducao() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("0", r.getValorIs());                // serviço não tem IS
        assertValor("500", r.getBaseCalculo());
        assertValor("80.00", r.getValorIbsEstadual());   // 500 * 16.00%
        assertValor("12.50", r.getValorIbsMunicipal());  // 500 * 2.50%
        assertValor("92.50", r.getValorIbs());
        assertValor("42.50", r.getValorCbs());           // 500 * 8.50%
        assertEquals("INTEGRAL", r.getRegimeAplicado());

        // Etapa 0 — INTEGRAL: redução 0, alíquotas cheias.
        assertEquals("000001", r.getCClassTrib());
        assertValor("16.00", r.getPercentualIbsUf());
        assertValor("2.50", r.getPercentualIbsMunicipal());
        assertValor("8.50", r.getPercentualCbs());
        assertValor("0", r.getPercentualReducaoAplicado());
    }

    /**
     * Item 7.7 — Prouni (art. 308, cClassTrib 200025): a redução atinge só a CBS, que zera; o
     * IBS segue na alíquota de referência CHEIA. Um {@code reducaoPercentual} único não consegue
     * expressar isso — exercita o override por tributo de {@code fiscal.aliquota_regime_tributo}.
     */
    @Test
    void ex6_prouni_reduzSoCbs() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("08.01").cClassTrib("200025").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1000", r.getBaseCalculo());
        assertValor("160.00", r.getValorIbsEstadual());  // 1000 * 16.00% — IBS SEM redução
        assertValor("25.00", r.getValorIbsMunicipal());   // 1000 * 2.50%
        assertValor("185.00", r.getValorIbs());
        assertValor("0", r.getValorCbs());                // CBS zerada (override 100%)
        assertEquals("PROUNI", r.getRegimeAplicado());

        // Etapa 0 — override por tributo: percentuais efetivos refletem o override (IBS cheio,
        // CBS zerado), mas percentualReducaoAplicado é o reducaoPercentual NOMINAL do regime (0),
        // não o override — os percentuais de IBS/CBS já carregam o efeito real por tributo.
        assertEquals("200025", r.getCClassTrib());
        assertValor("16.00", r.getPercentualIbsUf());
        assertValor("2.50", r.getPercentualIbsMunicipal());
        assertValor("0", r.getPercentualCbs());
        assertValor("0", r.getPercentualReducaoAplicado());
    }

    /**
     * Item 7.7 — serviço financeiro (art. 233, cClassTrib 010002): a soma IBS+CBS é travada em
     * valor ABSOLUTO, não reduzida em percentual. O fake usa 13,50% (metade da referência 27,00%
     * de 2033) pra dividir exato; o motor faz o rateio proporcional entre as 3 componentes
     * (16,00/2,50/8,50) preservando o peso relativo — ver {@code fatoresEfetivos}.
     */
    @Test
    void ex7_servicoFinanceiro_aliquotaAbsoluta() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("15.01").cClassTrib("010002").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1000", r.getBaseCalculo());
        assertValor("80.00", r.getValorIbsEstadual());   // 1000 * (16.00% * 0.5)
        assertValor("12.50", r.getValorIbsMunicipal());   // 1000 * (2.50% * 0.5)
        assertValor("92.50", r.getValorIbs());
        assertValor("42.50", r.getValorCbs());             // 1000 * (8.50% * 0.5)
        assertValor("135.00", r.getValorIbs().add(r.getValorCbs())); // 13,50% travado da base
        assertEquals("SERVICO_FINANCEIRO", r.getRegimeAplicado());

        // Etapa 0 — override de alíquota ABSOLUTA: percentuais efetivos já rateados (fator 0.5).
        assertEquals("010002", r.getCClassTrib());
        assertValor("8.00", r.getPercentualIbsUf());       // 16.00% * 0.5
        assertValor("1.25", r.getPercentualIbsMunicipal()); // 2.50% * 0.5
        assertValor("4.25", r.getPercentualCbs());          // 8.50% * 0.5
        assertValor("0", r.getPercentualReducaoAplicado());
    }

    @Test
    void mei_naoDestaca_zeraTudo() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_MEI).build(), null);

        assertValor("0", r.getValorIbs());
        assertValor("0", r.getValorCbs());
        assertValor("10000", r.getBaseCalculo());
        assertEquals("5101", r.getCfop()); // caminho zerado() também devolve o CFOP declarado
    }

    @Test
    void splitPayment_flagLigada_espelhaTributos() {
        MotorFiscalService comSplit = motorCom(new SplitPaymentProperties(true, Set.of()));

        OperacaoFiscalDTO r = comSplit.calcular(notebookSplit(true), null);
        assertValor("1850.00", r.getValorSplitIbs());
        assertValor("850.00", r.getValorSplitCbs());

        // Flag ligada mas forma de pagamento não splitável: campo presente, valor zero.
        OperacaoFiscalDTO semSplitNoPagamento = comSplit.calcular(notebookSplit(false), null);
        assertValor("0", semSplitNoPagamento.getValorSplitIbs());
        assertValor("0", semSplitNoPagamento.getValorSplitCbs());
    }

    @Test
    void splitPayment_flagDesligada_naoEmiteCampos() {
        OperacaoFiscalDTO r = motor.calcular(notebookSplit(true), TENANT_PILOTO);

        assertNull(r.getValorSplitIbs());
        assertNull(r.getValorSplitCbs());
        assertValor("1850.00", r.getValorIbs());   // flag não altera o cálculo do tributo
    }

    @Test
    void splitPayment_ligadoApenasParaTenantDaAllowlist() {
        MotorFiscalService porTenant = motorCom(new SplitPaymentProperties(false, Set.of(TENANT_PILOTO)));

        OperacaoFiscalDTO ligado = porTenant.calcular(notebookSplit(true), TENANT_PILOTO);
        assertValor("1850.00", ligado.getValorSplitIbs());

        OperacaoFiscalDTO outroTenant = porTenant.calcular(notebookSplit(true), "tenant-fora-da-lista");
        assertNull(outroTenant.getValorSplitIbs());
    }

    @Test
    void splitLigado_semFormaPagamento_lancaFiscalException() {
        MotorFiscalService comSplit = motorCom(new SplitPaymentProperties(true, Set.of()));

        FiscalException ex = assertThrows(FiscalException.class,
                () -> comSplit.calcular(notebookSplit(null), null));
        assertEquals(Constants.FISCAL_SPLIT_SEM_FORMA_PAGAMENTO, ex.getCodigo());

        // com o split desligado o campo continua opcional — não quebra quem não usa split
        assertNull(motor.calcular(notebookSplit(null), null).getValorSplitIbs());
    }

    @Test
    void ncmEServico_juntos_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5933").ncm("84713012").codigoServico("4.01")
                        .ibgeDestino(SP).ibgeLocalPrestacao(SP)
                        .valorOperacao(new BigDecimal("300")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_NCM_E_SERVICO_CONFLITANTES, ex.getCodigo());
    }

    @Test
    void semNcmNemServico_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_NCM_OU_SERVICO_OBRIGATORIO, ex.getCodigo());
    }

    @Test
    void servicoSemCClassTrib_lancaFiscalException() {
        // Sem cClassTrib não dá pra saber se o serviço tem redução: cair em PADRAO tributaria
        // cheio um serviço possivelmente desonerado — erro CONTRA o contribuinte, e calado.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5933").codigoServico("4.01").ibgeLocalPrestacao(SP)
                        .valorOperacao(new BigDecimal("300")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_CCLASSTRIB_OBRIGATORIO, ex.getCodigo());
    }

    @Test
    void servicoComCClassTribNaoAdmitido_lancaFiscalException() {
        // 200048 é hotelaria: existe no Anexo VIII, mas não vale para o item 4.01 (saúde).
        // Sem a checagem cairia em PADRAO e tributaria cheio sem avisar ninguém.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5933").codigoServico("4.01").cClassTrib("200048").ibgeLocalPrestacao(SP)
                        .valorOperacao(new BigDecimal("300")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_CCLASSTRIB_INVALIDO_PARA_SERVICO, ex.getCodigo());
    }

    @Test
    void tipoDocumentoTrocado_lancaFiscalException() {
        // NFS-e é documento de serviço e NF-e/NFC-e de produto: trocar isso muda o destino do IBS
        // (local da prestação x município do destinatário), então é 400 e não fallback.
        FiscalException comNcm = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .tipoDocumento(Constants.FISCAL_TIPO_DOC_NFSE)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_TIPO_DOCUMENTO_INCOMPATIVEL, comNcm.getCodigo());

        FiscalException comServico = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5933").codigoServico("4.01").cClassTrib("200029").ibgeLocalPrestacao(SP)
                        .tipoDocumento(Constants.FISCAL_TIPO_DOC_NFE)
                        .valorOperacao(new BigDecimal("300")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_TIPO_DOCUMENTO_INCOMPATIVEL, comServico.getCodigo());
    }

    /** CT-e fica FORA da regra (transporte ainda não é tratado) e o campo segue opcional. */
    @Test
    void tipoDocumentoCoerenteOuCte_calculaNormalmente() {
        assertValor("1850.00", motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .tipoDocumento(Constants.FISCAL_TIPO_DOC_NFCE)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null).getValorIbs());

        assertValor("1850.00", motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .tipoDocumento("CTe")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null).getValorIbs());
    }

    /**
     * ZFM não tem tratamento implementado: o item é tributado como nacional (imposto possivelmente
     * a mais), então o aviso tem que sair na memória de cálculo — nunca calado.
     */
    @Test
    void origemZfm_avisaNaMemoriaCalculo_semAlterarOCalculo() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP).origemProduto(Constants.FISCAL_ORIGEM_ZFM)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertTrue(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_ORIGEM_ZFM));
        assertValor("1850.00", r.getValorIbs());   // aviso não altera o tributo

        OperacaoFiscalDTO nacional = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP).origemProduto("NACIONAL")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertFalse(nacional.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_ORIGEM_ZFM));
    }

    /**
     * H3: município sem alíquota própria cai na de referência (fiscal-023) — mesmo número de A1,
     * mas com aviso. O silêncio é que seria perigoso: se o ente publicou alíquota própria e a carga
     * não tem, o imposto sai errado sem ninguém notar.
     */
    @Test
    void municipioSemAliquotaPropria_avisaSemAlterarOCalculo() {
        String avisoRio = Constants.FISCAL_AVISO_ALIQUOTA_REFERENCIA.formatted(RJ);

        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(RJ)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertTrue(r.getMemoriaCalculo().contains(avisoRio));
        assertValor("1850.00", r.getValorIbs());   // referência não muda o número, só avisa
        assertValor("850.00", r.getValorCbs());

        // São Paulo tem linha própria no fake: mesmo valor, sem aviso.
        OperacaoFiscalDTO comLinhaPropria = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertFalse(comLinhaPropria.getMemoriaCalculo().stream()
                .anyMatch(l -> l.startsWith("AVISO: município")));
    }

    /**
     * 7.14: frete, seguro e acessórias ENTRAM na base; desconto incondicional SAI.
     * 10000 + 500 + 100 + 50 − 200 = 10450 → IBS 16,00% + 2,50% e CBS 8,50% sobre 10450.
     */
    @Test
    void baseComposta_acrescimosEntram_descontoSai() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000"))
                .valorFrete(new BigDecimal("500")).valorSeguro(new BigDecimal("100"))
                .valorOutrasDespesas(new BigDecimal("50")).valorDesconto(new BigDecimal("200"))
                .dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("10450", r.getBaseCalculo());
        assertValor("1672.00", r.getValorIbsEstadual());
        assertValor("261.25", r.getValorIbsMunicipal());
        assertValor("1933.25", r.getValorIbs());
        assertValor("888.25", r.getValorCbs());
        assertTrue(r.getMemoriaCalculo().stream().anyMatch(l -> l.startsWith("Valor tributável:")));

        // Sem componentes a linha da composição não sai — o valor da operação já É a base.
        OperacaoFiscalDTO semComponentes = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertFalse(semComponentes.getMemoriaCalculo().stream()
                .anyMatch(l -> l.startsWith("Valor tributável:")));
    }

    /** O IS incide sobre a base JÁ composta: (100 + 20) × 150% = 180, e integra a base → 300. */
    @Test
    void baseComposta_isIncideSobreOTotal() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("24022000").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("100")).valorFrete(new BigDecimal("20"))
                .dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("180.00", r.getValorIs());
        assertValor("300", r.getBaseCalculo());
        assertValor("48.00", r.getValorIbsEstadual());
        assertValor("7.50", r.getValorIbsMunicipal());
        assertValor("25.50", r.getValorCbs());
    }

    /** Caminho de retorno antecipado (alíquota zero) também devolve a base COMPOSTA: 500 + 20. */
    @Test
    void baseComposta_valeParaCaminhoDeAliquotaZero() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("10063021").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("500")).valorFrete(new BigDecimal("20"))
                .dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("520", r.getBaseCalculo());
        assertValor("0", r.getValorIbs());
    }

    /** Desconto que zera ou inverte a operação é erro de entrada, não base negativa tributada. */
    @Test
    void descontoMaiorOuIgualAoValor_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).valorDesconto(new BigDecimal("100"))
                        .dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_DESCONTO_MAIOR_QUE_OPERACAO, ex.getCodigo());
    }

    /** Item 4 — crédito de entrada: CFOP 1102 credita IBS+CBS integral, sem redução (PADRAO). */
    @Test
    void entrada_creditaIbsECbsIntegral() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("1102").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1850.00", r.getValorCreditoIbs());
        assertValor("850.00", r.getValorCreditoCbs());
        assertEquals("PADRAO", r.getRegimeAplicado());
        assertEquals("1102", r.getCfop()); // CFOP de entrada declarado sai no resultado
        // entrada não é tributo devido: campos de saída não se aplicam
        assertNull(r.getValorIbs());
        assertNull(r.getValorCbs());
        assertNull(r.getValorIs());

        // Etapa 0 — entrada também expõe os percentuais (já calculados pra rateio do crédito).
        assertValor("16.00", r.getPercentualIbsUf());
        assertValor("2.50", r.getPercentualIbsMunicipal());
        assertValor("8.50", r.getPercentualCbs());
        assertValor("0", r.getPercentualReducaoAplicado());
    }

    /** Vedação: uso e consumo pessoal zera o crédito inteiro, mesmo com CFOP creditável. */
    @Test
    void entrada_usoConsumoPessoal_naoGeraCredito() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("1102").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .usoConsumoPessoal(true).build(), null);

        assertValor("0", r.getValorCreditoIbs());
        assertValor("0", r.getValorCreditoCbs());
    }

    /** Entrada destinada a saída desonerada credita só o complemento (proporcional). */
    @Test
    void entrada_saidaDesonerada_creditaProporcional() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("1102").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .percentualSaidaDesonerada(new BigDecimal("40")).build(), null);

        assertValor("1110.00", r.getValorCreditoIbs());  // 1850,00 * (1 - 40%)
        assertValor("510.00", r.getValorCreditoCbs());   // 850,00 * (1 - 40%)
    }

    /** CFOP sem direito a crédito (ex.: uso e consumo) zera, independente do valor da operação. */
    @Test
    void entrada_cfopSemDireitoACredito_zeraCredito() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("1556").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("0", r.getValorCreditoIbs());
        assertValor("0", r.getValorCreditoCbs());
    }

    /** Split payment é conceito só de saída — entrada não precisa declarar splitPaymentAplicavel. */
    @Test
    void entrada_comSplitLigado_naoExigeFormaPagamento() {
        MotorFiscalService comSplit = motorCom(new SplitPaymentProperties(true, Set.of()));

        OperacaoFiscalDTO r = comSplit.calcular(MotorFiscalRequest.builder()
                .cfop("1102").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1850.00", r.getValorCreditoIbs());
    }

    @Test
    void cfopDesconhecido_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("9999").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_CFOP_NAO_ENCONTRADO, ex.getCodigo());
    }

    // ── Etapa 0 (§11) — CST-ICMS/CSOSN resolvido ──

    @Test
    void cstIcms_regimeNormal_integral() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)   // sem linha de regime -> PADRAO -> INTEGRAL
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertEquals("00", r.getCstIcms());
        assertNull(r.getCsosn());
    }

    @Test
    void cstIcms_regimeNormal_reduzida() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("21069090").ibgeDestino(SP)   // retaguarda ANEXO_VI_60 (redução 60%)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertEquals("20", r.getCstIcms());
    }

    /** ISENTA é o caso que passa pelo early-return de zerado() — precisa resolver ANTES dele. */
    @Test
    void cstIcms_regimeNormal_isenta_mesmoNoCaminhoZerado() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("10063021").ibgeDestino(SP)   // ANEXO_I_ZERO
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertEquals("40", r.getCstIcms());
    }

    @Test
    void csosn_simplesNacional_integral() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_SIMPLES_NACIONAL).build(), null);
        assertEquals("102", r.getCsosn());
        assertNull(r.getCstIcms());
    }

    @Test
    void csosn_simplesNacional_isenta() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("10063021").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_SIMPLES_NACIONAL).build(), null);
        assertEquals("400", r.getCsosn());
    }

    /** Serviço não tem ICMS: CST/CSOSN saem null mesmo em regime normal integral. */
    @Test
    void servico_naoResolveCstIcms() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertNull(r.getCstIcms());
        assertNull(r.getCsosn());
    }

    // ── Etapa 0 (§11) — CFOP resolvido por naturezaOperacao + UF ──

    @Test
    void cfopResolvido_ambitoInterno() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .naturezaOperacao(Constants.NATUREZA_OPERACAO_VENDA).ufOrigem("SP").ufDestino("SP")
                .ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertTrue(r.getMemoriaCalculo().stream().anyMatch(l -> l.contains("CFOP resolvido: 5102")));
        assertEquals("5102", r.getCfop());
    }

    @Test
    void cfopResolvido_ambitoInterestadual() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .naturezaOperacao(Constants.NATUREZA_OPERACAO_VENDA).ufOrigem("SP").ufDestino("RJ")
                .ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertTrue(r.getMemoriaCalculo().stream().anyMatch(l -> l.contains("CFOP resolvido: 6102")));
        assertEquals("6102", r.getCfop());
    }

    @Test
    void cfopAusente_semNaturezaOperacao_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_NATUREZA_OPERACAO_OBRIGATORIA, ex.getCodigo());
    }

    @Test
    void cfopAusente_semUf_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .naturezaOperacao(Constants.NATUREZA_OPERACAO_VENDA)
                        .ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_UF_OBRIGATORIA_RESOLUCAO_CFOP, ex.getCodigo());
    }

    @Test
    void cfopAusente_naturezaSemRegraCadastrada_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .naturezaOperacao("DEVOLUCAO").ufOrigem("SP").ufDestino("SP")
                        .ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_CFOP_REGRA_NAO_ENCONTRADA, ex.getCodigo());
    }

    @Test
    void memoriaCalculo_naoVazia_paraOperacaoTributada() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertTrue(r.getMemoriaCalculo().stream().anyMatch(l -> l.contains("CBS")));
    }

    /**
     * PADRAO = sem linha de regime, tributando cheio: tem que aparecer na memória de cálculo,
     * nunca calado. INTEGRAL (classificação declarada, redução 0) também tributa cheio, mas
     * NÃO é aviso — se avisasse nos dois o aviso perderia o sentido.
     */
    @Test
    void regimePadrao_avisaNaMemoriaCalculo_integralNao() {
        OperacaoFiscalDTO semRegime = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)   // NCM sem linha no fake
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertEquals(Constants.REGIME_DIF_PADRAO, semRegime.getRegimeAplicado());
        assertTrue(semRegime.getMemoriaCalculo().stream()
                .anyMatch(l -> l.contains("sem regime cadastrado") && l.contains("84713012")));

        OperacaoFiscalDTO integral = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertFalse(integral.getMemoriaCalculo().stream()
                .anyMatch(l -> l.contains("sem regime cadastrado")));
    }

    // ── Fatia 3c — legado (ICMS/ISS) durante a transição 2026-2033 ──

    @Test
    void legado_icms_produto_transicao2029() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("SP")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1620.00", r.getValorIcms()); // 10000 * 18% (fallback SP) * 90% remanescente
        assertNull(r.getValorIss());

        // Etapa 0 — legado ICMS: aliqNominal/pReducaoBase propagados sem recalcular, modBC fixo.
        assertValor("18.00", r.getPercentualIcmsNominal());
        assertValor("0", r.getPercentualReducaoBaseIcms());
        assertEquals(Constants.FISCAL_ICMS_MODBC_VALOR_OPERACAO, r.getModalidadeBaseCalculoIcms());
    }

    @Test
    void legado_2026_avisaPisCofinsApuracaoExterna() {
        // Item 7.9: 2026 é ano de teste (art. 348, LC 214/2025) — motor calcula o legado normal
        // e só avisa que PIS/COFINS é apurado fora daqui, nunca tenta compensar sozinho.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("SP")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2026, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("1800.00", r.getValorIcms()); // 10000 * 18% (fallback SP) * 100% remanescente
        assertTrue(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
    }

    private static MotorFiscalRequest.MotorFiscalRequestBuilder vendaProduto2026(String regime) {
        return MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("SP")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2026, 3, 15))
                .regimeEmpresa(regime);
    }

    @Test
    void pisCofins_lucroPresumido2026_calculaCumulativoSemIcmsNaBase() {
        OperacaoFiscalDTO r = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO).build(), null);

        assertValor("1800.00", r.getValorIcms());
        assertValor("8200.00", r.getBaseCalculoPisCofins()); // 10000 − ICMS 1800 (Tema 69)
        assertValor("53.30", r.getValorPis());               // 0,65%
        assertValor("246.00", r.getValorCofins());           // 3,00%
        assertEquals(Constants.FISCAL_CST_PIS_COFINS_TRIBUTAVEL_BASICA, r.getCstPisCofins());
        assertFalse(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
    }

    @Test
    void pisCofins_regimeEspecialDeclarado_ficaNullComAviso() {
        OperacaoFiscalDTO r = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO)
                .pisCofinsRegimeEspecial(true).build(), null);

        assertNull(r.getValorPis());
        assertNull(r.getValorCofins());
        assertNull(r.getCstPisCofins());
        assertTrue(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_REGIME_ESPECIAL));
    }

    @Test
    void pisCofins_lucroReal2026_naoCalcula() {
        OperacaoFiscalDTO r = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_REAL).build(), null);

        assertNull(r.getValorPis());
        assertTrue(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
    }

    // Transição jan–mar/2027 (roteiro-teste-transicao-marco-2027.md, casos 2-4, 6, 7, 24 e 25).
    @Test
    void transicao2027_lucroPresumido_pisCofinsAteOUltimoDiaDeFevereiro() {
        for (LocalDate data : List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 28))) {
            OperacaoFiscalDTO r = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO)
                    .dataCompetencia(data).build(), null);

            assertValor("1040.00", r.getValorCbs());
            assertValor("10.00", r.getValorIbs());
            assertValor("53.30", r.getValorPis());
            assertValor("246.00", r.getValorCofins());
        }

        OperacaoFiscalDTO marco = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO)
                .dataCompetencia(LocalDate.of(2027, 3, 1)).build(), null);

        assertValor("1040.00", marco.getValorCbs());
        assertNull(marco.getValorPis());
        assertNull(marco.getValorCofins());
        assertNull(marco.getCstPisCofins());
    }

    @Test
    void transicao2027_lucroReal_avisoDeApuracaoExternaSoAteFevereiro() {
        OperacaoFiscalDTO fevereiro = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_REAL)
                .dataCompetencia(LocalDate.of(2027, 2, 15)).build(), null);
        OperacaoFiscalDTO marco = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_REAL)
                .dataCompetencia(LocalDate.of(2027, 3, 1)).build(), null);

        assertTrue(fevereiro.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
        assertFalse(marco.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
    }

    @Test
    void transicao2027_impostoSeletivoSoAPartirDeMarco() {
        MotorFiscalRequest.MotorFiscalRequestBuilder cigarro = vendaProduto2026(Constants.REGIME_LUCRO_REAL)
                .ncm("24022000");

        OperacaoFiscalDTO fevereiro = motor.calcular(cigarro.dataCompetencia(LocalDate.of(2027, 2, 15)).build(), null);
        assertValor("0", fevereiro.getValorIs());
        assertValor("10000", fevereiro.getBaseCalculo());

        OperacaoFiscalDTO marco = motor.calcular(cigarro.dataCompetencia(LocalDate.of(2027, 3, 1)).build(), null);
        assertValor("15000.00", marco.getValorIs());
        assertValor("25000", marco.getBaseCalculo());
    }

    @Test
    void pisCofins_competencia2027_tributoExtintoSemCalculoNemAviso() {
        OperacaoFiscalDTO r = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO)
                .dataCompetencia(LocalDate.of(2027, 3, 15)).build(), null);

        assertNull(r.getValorPis());
        assertFalse(r.getMemoriaCalculo().contains(Constants.FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA));
    }

    @Test
    void pisCofins_servicoLucroPresumido2026_calculaCumulativoSobreValorCheio() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("4.01").cClassTrib("200029").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2026, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_PRESUMIDO).build(), null);

        assertValor("1000", r.getBaseCalculoPisCofins()); // serviço: sem ICMS, ISS permanece na base
        assertValor("6.50", r.getValorPis());
        assertValor("30.00", r.getValorCofins());
        assertEquals(Constants.FISCAL_CST_PIS_COFINS_TRIBUTAVEL_BASICA, r.getCstPisCofins());
    }

    @Test
    void baseIbsCbs_flagLigada_excluiIcmsPisCofinsDaBase() {
        OperacaoFiscalDTO off = motor.calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO).build(), null);
        OperacaoFiscalDTO on = motorComBaseSemLegado()
                .calcular(vendaProduto2026(Constants.REGIME_LUCRO_PRESUMIDO).build(), null);

        assertValor("10000", off.getBaseCalculo());
        assertValor("7900.70", on.getBaseCalculo()); // 10000 − ICMS 1800 − PIS 53,30 − COFINS 246
    }

    @Test
    void zerado_aliquotaZero_carregaCClassTribEPercentuaisZerados() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5102").ncm("10063021").ibgeDestino(SP).cClassTrib("200003")
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertEquals("ANEXO_I_ZERO", r.getRegimeAplicado());
        assertEquals("200003", r.getCClassTrib());
        assertValor("0", r.getPercentualIbsUf());
        assertValor("0", r.getPercentualIbsMunicipal());
        assertValor("0", r.getPercentualCbs());
        assertValor("100", r.getPercentualReducaoAplicado());
    }

    private static MotorFiscalRequest.MotorFiscalRequestBuilder itemDocumento() {
        return MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("100")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL);
    }

    @Test
    void documento_ratearFreteComResiduoDeCentavos_somaBateComCabecalho() {
        DocumentoFiscalDTO d = motor.calcularDocumento(DocumentoFiscalRequest.builder()
                .itens(java.util.List.of(itemDocumento().build(), itemDocumento().build(), itemDocumento().build()))
                .valorFrete(new BigDecimal("10.00")).build(), null);

        assertEquals(3, d.itens().size());
        assertValor("310", d.baseCalculo()); // 300 de itens + 10,00 de frete, sem perder centavo
        assertValor("103.34", d.itens().get(0).getBaseCalculo()); // resíduo no item de maior valor
        assertValor("103.33", d.itens().get(1).getBaseCalculo());
    }

    @Test
    void documento_componenteNoCabecalhoENoItem_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcularDocumento(
                DocumentoFiscalRequest.builder()
                        .itens(java.util.List.of(itemDocumento().valorFrete(new BigDecimal("1")).build()))
                        .valorFrete(new BigDecimal("10.00")).build(), null));
        assertEquals(Constants.FISCAL_DOCUMENTO_COMPONENTE_DUPLICADO, ex.getCodigo());
    }

    @Test
    void legado_iss_servico_transicao2029() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("4.01").cClassTrib("200029").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("300")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);

        assertValor("13.50", r.getValorIss()); // 300 * 5% (referência) * 90% remanescente
        assertNull(r.getValorIcms());

        // Etapa 0 — legado ICMS só existe do lado produto; serviço fica null (mesmo padrão de valorIcms).
        assertNull(r.getPercentualIcmsNominal());
        assertNull(r.getPercentualReducaoBaseIcms());
        assertNull(r.getModalidadeBaseCalculoIcms());
    }

    @Test
    void legado_transicaoZero_naoCalculaIcmsNemIss() {
        // COMP = 2033, pctRemanescente 0: os 26 testes originais já provam isso implicitamente,
        // este só deixa explícito que os dois campos ficam null no regime permanente.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertNull(r.getValorIcms());
        assertNull(r.getValorIss());
    }

    @Test
    void legado_produtoSemUf_transicaoAtiva_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_UF_OBRIGATORIA_TRANSICAO, ex.getCodigo());
    }

    @Test
    void legado_icmsSemCobertura_lancaFiscalException() {
        // PR→PR não está na matriz do fake (só SP/MG/BA/RJ, issue #103): 400 em vez de assumir
        // ICMS zero.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .ufOrigem("PR").ufDestino("PR")
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_ICMS_SEM_COBERTURA, ex.getCodigo());
    }

    // Issue #103: venda interestadual de produto passou a exigir indFinal/indIEDest — os testes
    // abaixo declaram indIEDest=1 (contribuinte) para exercitar só o ICMS interestadual (achado
    // 2.2/#102), sem entrar no ramo de DIFAL (testado à parte mais abaixo).

    @Test
    void legado_icmsInterestadual_geralQuandoOrigemEDestinoSaoSulSudeste() {
        // Issue #102: SP→RJ retornava 400. Origem e destino são Sul/Sudeste (exceto ES) —
        // sem a redução de 7%, aplica a alíquota geral (Resolução do Senado 22/89).
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("RJ").indFinal("0").indIEDest("1")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("1080.00", r.getValorIcms()); // 10000 * 12% * 90% remanescente
        assertValor("12.00", r.getPercentualIcmsNominal());
        assertValor("0", r.getPercentualReducaoBaseIcms());
        assertValor("12.00", r.getPercentualIcmsInterestadual()); // issue #103: pICMSInter sempre sai
        assertNull(r.getValorIcmsUfDestino()); // contribuinte: sem DIFAL
    }

    @Test
    void legado_icmsInterestadual_reduzidaDeSulSudesteParaDemaisRegioes() {
        // SP→BA: origem Sul/Sudeste (exceto ES) para Nordeste — 7% (Resolução do Senado 22/89).
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("BA").indFinal("0").indIEDest("1")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("630.00", r.getValorIcms()); // 10000 * 7% * 90% remanescente
        assertValor("7.00", r.getPercentualIcmsNominal());
    }

    @Test
    void legado_icmsInterestadual_baParaSp_geral12Porcento() {
        // BA→SP: origem FORA de Sul/Sudeste — sempre alíquota geral, mesmo com destino nela.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("BA").ufDestino("SP").indFinal("0").indIEDest("1")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("1080.00", r.getValorIcms());
        assertValor("12.00", r.getPercentualIcmsInterestadual());
    }

    @Test
    void legado_icmsInterestadual_esParaSp_geral12Porcento() {
        // ES→SP: ES fica de fora do conjunto Sul/Sudeste (só SP/RJ/MG/PR/SC/RS) — geral, mesmo
        // origem estando na região Sudeste.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("ES").ufDestino("SP").indFinal("0").indIEDest("1")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("1080.00", r.getValorIcms());
        assertValor("12.00", r.getPercentualIcmsInterestadual());
    }

    @Test
    void legado_icmsInterestadual_produtoEstrangeiro_calcula4Porcento() {
        // Issue #103: Resolução 13/2012 (4% em bem importado) agora é real — antes só avisava e
        // caía na alíquota padrão (ver AliquotaInterestadual, ponytail sobre conteúdo de importação).
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("BA").origemProduto(Constants.FISCAL_ORIGEM_ESTRANGEIRO)
                .indFinal("0").indIEDest("1")
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("360.00", r.getValorIcms()); // 10000 * 4% * 90% remanescente
        assertValor("4.00", r.getPercentualIcmsInterestadual());
    }

    @Test
    void legado_interestadualSemIndicadoresDestinatario_lancaFiscalException() {
        // Issue #103, achado 2.2: sem indFinal/indIEDest não dá pra saber se cabe DIFAL.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .ufOrigem("SP").ufDestino("MG")
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_DESTINATARIO_INDICADORES_OBRIGATORIOS, ex.getCodigo());
    }

    @Test
    void legado_interestadualContribuinte_semDifal() {
        // indIEDest=1 (contribuinte): DIFAL não se aplica, mesmo com indFinal=1 — o recolhimento é
        // do destinatário, fora do motor (§5.1 do plano de Fase B).
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("MG").indFinal("1").indIEDest("1")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertNull(r.getBaseCalculoUfDestino());
        assertNull(r.getValorIcmsUfDestino());
        assertNull(r.getValorFcpUfDestino());
        assertValor("12.00", r.getPercentualIcmsInterestadual());
    }

    @Test
    void legado_interestadualConsumidorFinalNaoContribuinte_baseUnica_calculaDifal() {
        // SP→MG, consumidor final não contribuinte (indFinal=1, indIEDest=9). MG é UNICA no fake.
        // pInter=12% (ambos Sul/Sudeste); interno MG=18%, sem FCP.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("MG").indFinal("1").indIEDest("9")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("108.00", r.getValorIcms());              // ICMS origem: 1000*12%*90%
        assertValor("1000.00", r.getBaseCalculoUfDestino());  // base única = valor tributável
        assertValor("18.00", r.getPercentualIcmsUfDestino());
        assertValor("54.00", r.getValorIcmsUfDestino());      // (1000*(18-12)%)*90% = 60*0,9
        assertValor("0.00", r.getValorFcpUfDestino());
        assertValor("100", r.getPercentualPartilhaDestino());
        assertValor("0.00", r.getValorIcmsUfRemetente());
    }

    @Test
    void legado_interestadualConsumidorFinalNaoContribuinte_baseDupla_calculaDifal() {
        // SP→BA, consumidor final não contribuinte. BA é DUPLA no fake. pInter=7% (SP Sul/Sudeste
        // → BA fora); interno BA=20%, sem FCP. Números escolhidos pra dividir exato (issue #103,
        // Conv. ICMS 236/2021 — conferir com o contador antes de produção real).
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("BA").indFinal("1").indIEDest("9")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("63.00", r.getValorIcms());                // ICMS origem: 1000*7%*90%
        assertValor("1162.50", r.getBaseCalculoUfDestino());   // (1000-70)/(1-20%) = 930/0,8
        assertValor("146.25", r.getValorIcmsUfDestino());      // (232,5-70)*90% = 162,5*0,9
        assertValor("0.00", r.getValorFcpUfDestino());
    }

    @Test
    void legado_interestadualConsumidorFinalNaoContribuinte_destinoRj_separaFcp() {
        // SP→RJ, consumidor final não contribuinte. RJ interno pós-desmembramento (issue #103):
        // 20% ICMS + 2% FCP (era 22% cheio antes do fiscal-schema-019). RJ é UNICA no fake.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("SP").ufDestino("RJ").indFinal("1").indIEDest("9")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("108.00", r.getValorIcms());               // ICMS origem: 1000*12%*90%
        assertValor("1000.00", r.getBaseCalculoUfDestino());
        assertValor("72.00", r.getValorIcmsUfDestino());       // (1000*(20-12)%)*90% = 80*0,9
        assertValor("18.00", r.getValorFcpUfDestino());        // (1000*2%)*90% = 20*0,9
        assertValor("2.00", r.getPercentualFcpUfDestino());
    }

    @Test
    void legado_icmsInterno_comFcp_calculaValorFcp() {
        // Operação interna RJ→RJ (achado 2.3): FCP embutido antes (22%) sai à parte agora — ICMS
        // 20% + FCP 2% somam o mesmo total, só itemizado.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .ufOrigem("RJ").ufDestino("RJ")
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertValor("180.00", r.getValorIcms()); // 1000*20%*90%
        assertValor("18.00", r.getValorFcp());   // 1000*2%*90%
        assertValor("2.00", r.getPercentualFcp());
    }

    @Test
    void anoForaDaCurvaDeTransicao_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .ufOrigem("SP").ufDestino("SP")
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(LocalDate.of(2025, 3, 15))
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_VIGENCIA_SEM_COBERTURA, ex.getCodigo());
    }

    // ── Fatia 3e — retenção na fonte (ISS/IRRF/CSRF/INSS) ──

    @Test
    void retencao_naoDeclarada_todosOsCamposNulos() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null);
        assertNull(r.getValorIssRetido());
        assertNull(r.getValorIrrf());
        assertNull(r.getValorCsrf());
        assertNull(r.getValorInss());
    }

    @Test
    void retencaoEmProduto_lancaFiscalException() {
        // Retenção na fonte é conceito de serviço (tomador retém do prestador) — declarar a flag
        // numa operação de produto é erro do chamador, não silenciosamente ignorado.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                        .reterIrrf(true)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null));
        assertEquals(Constants.FISCAL_RETENCAO_APENAS_SERVICO, ex.getCodigo());
    }

    @Test
    void retencao_issRetidoNaFonte_igualAoIssLegado() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("4.01").cClassTrib("200029").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("300")).dataCompetencia(LocalDate.of(2029, 3, 15))
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .issRetidoNaFonte(true).build(), null);
        assertValor("13.50", r.getValorIss());
        assertValor("13.50", r.getValorIssRetido());
    }

    @Test
    void retencao_irrf_calculaSobreValorTributavel() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterIrrf(true).build(), null);
        assertValor("150.00", r.getValorIrrf()); // 10000 * 1,50%
        assertNull(r.getValorCsrf());
        assertNull(r.getValorInss());
    }

    @Test
    void retencao_irrf_pisoMensal_dispensaSemAcumuloERetemComAcumulo() {
        // 500 * 1,50% = 7,50 — sozinho não supera o piso de 10,00 (Lei 13.137/2015 art. 67).
        OperacaoFiscalDTO semAcumulo = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterIrrf(true).build(), null);
        assertNull(semAcumulo.getValorIrrf());

        // Com 5,00 já retido no mês, o acumulado (5,00 + 7,50 = 12,50) supera o piso — retém só
        // a parcela desta operação (7,50), não o acumulado inteiro.
        OperacaoFiscalDTO comAcumulo = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("500")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterIrrf(true).valorAcumuladoMesIrrf(new BigDecimal("5.00")).build(), null);
        assertValor("7.50", comAcumulo.getValorIrrf());
    }

    @Test
    void retencao_csrf_acimaDoPiso_retem() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("6000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterCsrf(true).build(), null);
        assertValor("279.00", r.getValorCsrf()); // 6000 * 4,65%
    }

    @Test
    void retencao_csrf_noPisoOuAbaixo_dispensada() {
        // Piso é <= (igual dispensa): valor bruto igual a 5000,00 não supera o piso de 5000,00.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("5000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterCsrf(true).build(), null);
        assertNull(r.getValorCsrf());
    }

    @Test
    void retencao_inss_semPiso_sempreRetem() {
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal("1000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .reterInss(true).build(), null);
        assertValor("110.00", r.getValorInss()); // 1000 * 11,00%, piso 0 no fake
    }

    // ── Art. 57 §7º da LC 214/2025 (incluído pela LC 227/2026) — exclusão de base na revenda de
    // bem sem crédito na entrada. Base do ex1: notebook, 84713012, SP, 10000 → sem exclusão daria
    // IBS 1850,00 / CBS 850,00.

    @Test
    void vedacao57_valorAquisicaoMenorQueOperacao_excluiParcial() {
        // Exclusão = min(3000, 10000) = 3000 → base tributável 7000.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .bemSemCreditoNaEntrada(true).valorAquisicaoSemCredito(new BigDecimal("3000"))
                .build(), null);

        assertValor("7000", r.getBaseCalculo());
        assertValor("1295.00", r.getValorIbs());  // 7000 * (16,00% + 2,50%)
        assertValor("595.00", r.getValorCbs());   // 7000 * 8,50%
        assertTrue(r.getMemoriaCalculo().contains(
                Constants.FISCAL_MEMORIA_VEDACAO_57.formatted(new BigDecimal("3000"), new BigDecimal("3000"))));
    }

    @Test
    void vedacao57_valorAquisicaoMaiorQueOperacao_zeraABase() {
        // Exclusão travada no limite do valor da venda (min(15000, 10000) = 10000) → base zero.
        OperacaoFiscalDTO r = motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .bemSemCreditoNaEntrada(true).valorAquisicaoSemCredito(new BigDecimal("15000"))
                .build(), null);

        assertValor("0", r.getBaseCalculo());
        assertValor("0", r.getValorIbs());
        assertValor("0", r.getValorCbs());
    }

    @Test
    void vedacao57_flagDesligada_naoAlteraOCalculo() {
        // Regressão: sem o flag, comportamento idêntico ao ex1 (nenhum campo novo influencia).
        assertValor("1850.00", motor.calcular(MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL).build(), null).getValorIbs());
    }

    @Test
    void vedacao57_declaradaNaEntrada_lancaFiscalException() {
        // A vedação em si já foi decidida na entrada (item 4) — declarar o flag do §7º junto de
        // um CFOP de entrada não faz sentido, é erro do chamador, não ignorado calado.
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("1102").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                        .bemSemCreditoNaEntrada(true).build(), null));
        assertEquals(Constants.FISCAL_VEDACAO_57_APENAS_SAIDA, ex.getCodigo());
    }

    @Test
    void vedacao57_semValorDeAquisicao_lancaFiscalException() {
        FiscalException ex = assertThrows(FiscalException.class, () -> motor.calcular(
                MotorFiscalRequest.builder()
                        .cfop("5101").ncm("84713012").ibgeDestino(SP)
                        .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                        .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                        .bemSemCreditoNaEntrada(true).build(), null));
        assertEquals(Constants.FISCAL_VEDACAO_57_SEM_VALOR_AQUISICAO, ex.getCodigo());
    }

    /** Notebook do ex1 (IBS 1850,00 / CBS 850,00), variando só a aplicabilidade do split. */
    private static MotorFiscalRequest notebookSplit(Boolean splitAplicavel) {
        return MotorFiscalRequest.builder()
                .cfop("5101").ncm("84713012").ibgeDestino(SP)
                .valorOperacao(new BigDecimal("10000")).dataCompetencia(COMP)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL)
                .splitPaymentAplicavel(splitAplicavel).build();
    }

    // ── Lacunas apontadas pelo teste de mutação (PIT) ──────────────────────────────────────────

    private static MotorFiscalService motorCom(TabelaFiscalFake tabela) {
        return new MotorFiscalService(tabela, new SplitPaymentProperties(false, Set.of()),
                new BaseIbsCbsProperties(false));
    }

    private static MotorFiscalRequest.MotorFiscalRequestBuilder servicoSistemas(String valor, LocalDate competencia) {
        return MotorFiscalRequest.builder()
                .cfop("5933").codigoServico("1.01").cClassTrib("000001").ibgeLocalPrestacao(SP)
                .valorOperacao(new BigDecimal(valor)).dataCompetencia(competencia)
                .regimeEmpresa(Constants.REGIME_LUCRO_REAL);
    }

    private static MotorFiscalRequest.MotorFiscalRequestBuilder vendaInterestadualNaoContribuinte() {
        return itemDocumento().dataCompetencia(LocalDate.of(2029, 3, 15))
                .ufOrigem("SP").ufDestino("MG").indFinal("1").indIEDest("9");
    }

    private static void assertCodigo(String codigo, MotorFiscalService alvo, MotorFiscalRequest req) {
        assertEquals(codigo, assertThrows(FiscalException.class, () -> alvo.calcular(req, null)).getCodigo());
    }

    private static boolean temLinha(OperacaoFiscalDTO r, String prefixo) {
        return r.getMemoriaCalculo().stream().anyMatch(l -> l.startsWith(prefixo));
    }

    private DocumentoFiscalDTO documentoDeUmItem(DocumentoFiscalRequest.DocumentoFiscalRequestBuilder doc) {
        return motor.calcularDocumento(doc.itens(java.util.List.of(itemDocumento().build())).build(), null);
    }

    private static void assertRateio(DocumentoFiscalDTO d, String base, String frete, String seguro,
                                     String outras, String desconto) {
        assertValor(base, d.baseCalculo());
        assertTrue(d.itens().get(0).getMemoriaCalculo().contains(Constants.FISCAL_MEMORIA_RATEIO_DOCUMENTO
                .formatted(new BigDecimal(frete), new BigDecimal(seguro),
                        new BigDecimal(outras), new BigDecimal(desconto))));
    }

    @Test
    void documento_cadaComponenteDoCabecalhoIsolado_entraNaBaseENaMemoria() {
        BigDecimal dez = new BigDecimal("10.00");
        assertRateio(documentoDeUmItem(DocumentoFiscalRequest.builder().valorFrete(dez)),
                "110", "10.00", "0", "0", "0");
        assertRateio(documentoDeUmItem(DocumentoFiscalRequest.builder().valorSeguro(dez)),
                "110", "0", "10.00", "0", "0");
        assertRateio(documentoDeUmItem(DocumentoFiscalRequest.builder().valorOutrasDespesas(dez)),
                "110", "0", "0", "10.00", "0");
        assertRateio(documentoDeUmItem(DocumentoFiscalRequest.builder().valorDesconto(dez)),
                "90", "0", "0", "0", "10.00");
    }

    @Test
    void documento_semComponenteNoCabecalho_naoRegistraRateio() {
        OperacaoFiscalDTO semRateio = motor.calcular(itemDocumento().build(), null);

        assertEquals(semRateio.getMemoriaCalculo(),
                documentoDeUmItem(DocumentoFiscalRequest.builder()).itens().get(0).getMemoriaCalculo());
    }

    @Test
    void semCobertura_naSaidaENaEntrada_lancaFiscalException() {
        assertCodigo(Constants.FISCAL_REGIME_SEM_ALIQUOTA_CBS, motor,
                itemDocumento().regimeEmpresa("INEXISTENTE").build());
        assertCodigo(Constants.FISCAL_REGIME_SEM_ALIQUOTA_CBS, motor,
                itemDocumento().cfop("1102").regimeEmpresa("INEXISTENTE").build());
        assertCodigo(Constants.FISCAL_VIGENCIA_SEM_COBERTURA, motor,
                itemDocumento().cfop("1102").ibgeDestino("9999999").build());
        assertCodigo(Constants.FISCAL_VIGENCIA_SEM_COBERTURA, motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<com.l.erp.fiscalservice.services.fiscal.TransicaoAno> transicao(int ano) {
                return java.util.Optional.empty();
            }
        }), itemDocumento().build());
    }

    @Test
    void semCobertura_noLegado_lancaFiscalException() {
        assertCodigo(Constants.FISCAL_ISS_SEM_COBERTURA, motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<com.l.erp.fiscalservice.services.fiscal.AliquotaIss> aliquotaIss(
                    String ibge, String item, LocalDate competencia) {
                return java.util.Optional.empty();
            }
        }), servicoSistemas("1000", LocalDate.of(2029, 3, 15)).build());

        // Falta só a alíquota interna do DESTINO (MG→MG); a interestadual segue resolvendo.
        assertCodigo(Constants.FISCAL_ICMS_SEM_COBERTURA, motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<com.l.erp.fiscalservice.services.fiscal.RegimeIcms> aliquotaIcms(
                    String tenant, String ncm, String origem, String destino, LocalDate competencia) {
                return "MG".equals(origem) ? java.util.Optional.empty()
                        : super.aliquotaIcms(tenant, ncm, origem, destino, competencia);
            }
        }), vendaInterestadualNaoContribuinte().build());

        assertCodigo(Constants.FISCAL_DIFAL_SEM_COBERTURA, motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<String> metodoBaseDifal(String uf, LocalDate competencia) {
                return java.util.Optional.empty();
            }
        }), vendaInterestadualNaoContribuinte().build());
    }

    @Test
    void retencaoSemAliquota_lancaFiscalException() {
        MotorFiscalService semRetencao = motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<com.l.erp.fiscalservice.services.fiscal.AliquotaRetencao> retencao(
                    String tenant, String tributo) {
                return java.util.Optional.empty();
            }
        });

        assertCodigo(Constants.FISCAL_TRIBUTO_SEM_ALIQUOTA_RETENCAO, semRetencao,
                servicoSistemas("1000", COMP).reterIrrf(true).build());
        assertCodigo(Constants.FISCAL_TRIBUTO_SEM_ALIQUOTA_RETENCAO, semRetencao,
                servicoSistemas("1000", COMP).reterCsrf(true).build());
        assertCodigo(Constants.FISCAL_TRIBUTO_SEM_ALIQUOTA_RETENCAO, semRetencao,
                servicoSistemas("1000", COMP).reterInss(true).build());
    }

    @Test
    void retencao_exatamenteNoPiso_dispensa() {
        // IRRF: 500 * 1,50% = 7,50 + 2,50 já acumulado = 10,00 (o piso).
        assertNull(motor.calcular(servicoSistemas("500", COMP).reterIrrf(true)
                .valorAcumuladoMesIrrf(new BigDecimal("2.50")).build(), null).getValorIrrf());

        MotorFiscalService inssComPiso = motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.Optional<com.l.erp.fiscalservice.services.fiscal.AliquotaRetencao> retencao(
                    String tenant, String tributo) {
                return java.util.Optional.of(new com.l.erp.fiscalservice.services.fiscal.AliquotaRetencao(
                        new BigDecimal("11.00"), new BigDecimal("1000.00")));
            }
        });
        assertNull(inssComPiso.calcular(servicoSistemas("1000", COMP).reterInss(true).build(), null)
                .getValorInss());
    }

    @Test
    void memoria_issRetido_distingueComESemIssLegado() {
        assertTrue(temLinha(motor.calcular(servicoSistemas("300", LocalDate.of(2029, 3, 15))
                .issRetidoNaFonte(true).build(), null), "ISS retido na fonte pelo tomador: "));
        assertTrue(temLinha(motor.calcular(servicoSistemas("300", COMP)
                .issRetidoNaFonte(true).build(), null), "ISS retido na fonte: sem ISS legado"));
    }

    @Test
    void memoria_avisosDeReferenciaERegimePadrao() {
        assertTrue(motor.calcular(servicoSistemas("300", LocalDate.of(2029, 3, 15)).build(), null)
                .getMemoriaCalculo().contains(Constants.FISCAL_AVISO_ALIQUOTA_REFERENCIA.formatted(SP)));
        assertTrue(motor.calcular(itemDocumento().build(), null).getMemoriaCalculo()
                .contains(Constants.FISCAL_AVISO_REGIME_PADRAO
                        .formatted(Constants.FISCAL_TIPO_CODIGO_NCM, "84713012")));
    }

    @Test
    void memoria_fcpSoApareceQuandoHaAliquota() {
        LocalDate transicao = LocalDate.of(2029, 3, 15);

        assertTrue(temLinha(motor.calcular(itemDocumento().dataCompetencia(transicao)
                .ufOrigem("RJ").ufDestino("RJ").build(), null), "FCP: "));
        assertFalse(temLinha(motor.calcular(itemDocumento().dataCompetencia(transicao)
                .ufOrigem("SP").ufDestino("SP").build(), null), "FCP: "));
    }

    @Test
    void memoria_creditoProporcionalSoQuandoDeclarado() {
        assertTrue(temLinha(motor.calcular(itemDocumento().cfop("1102")
                .percentualSaidaDesonerada(new BigDecimal("40")).build(), null), "Crédito proporcional: 40%"));
        assertFalse(temLinha(motor.calcular(itemDocumento().cfop("1102").build(), null),
                "Crédito proporcional"));
    }

    @Test
    void pisCofins_percentuaisEMemoria_soNoCumulativo() {
        LocalDate ano2026 = LocalDate.of(2026, 3, 15);

        OperacaoFiscalDTO presumido = motor.calcular(itemDocumento().dataCompetencia(ano2026)
                .ufOrigem("SP").ufDestino("SP").regimeEmpresa(Constants.REGIME_LUCRO_PRESUMIDO).build(), null);
        assertEquals(Constants.FISCAL_PIS_CUMULATIVO_PCT, presumido.getPercentualPis());
        assertEquals(Constants.FISCAL_COFINS_CUMULATIVO_PCT, presumido.getPercentualCofins());
        assertTrue(presumido.getMemoriaCalculo().contains(Constants.FISCAL_MEMORIA_PIS_COFINS_CUMULATIVO
                .formatted(presumido.getValorPis(), presumido.getValorCofins())));

        OperacaoFiscalDTO real = motor.calcular(itemDocumento().dataCompetencia(ano2026)
                .ufOrigem("SP").ufDestino("SP").build(), null);
        assertNull(real.getPercentualPis());
        assertNull(real.getPercentualCofins());
    }

    @Test
    void listarCClassTribServico_repassaATabela() {
        var opcao = new com.l.erp.fiscalservice.services.fiscal.TabelaFiscal.CClassTribOpcao("000001", "Integral");
        MotorFiscalService alvo = motorCom(new TabelaFiscalFake() {
            @Override
            public java.util.List<CClassTribOpcao> cClassTribsServico() {
                return java.util.List.of(opcao);
            }
        });

        assertEquals(java.util.List.of(opcao), alvo.listarCClassTribServico());
    }
}
