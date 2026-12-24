package com.l.erp.operacoesservice.services.vendas;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.operacoesservice.domain.vendas.Pedido;
import com.l.erp.operacoesservice.domain.vendas.PedidoItem;
import com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot;
import com.l.erp.operacoesservice.domain.vendas.enumerators.StatusEmissaoPedido;
import com.l.erp.operacoesservice.domain.vendas.enumerators.TipoItemPedido;
import com.l.erp.operacoesservice.infra.client.CadastroServiceClient;
import com.l.erp.operacoesservice.infra.client.EmissaoFiscalClient;
import com.l.erp.operacoesservice.repository.vendas.PedidoItemFiscalSnapshotRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmissaoFaturamentoServiceTest {

    private static final Long TENANT = 7L;

    @Mock private PedidoRepository pedidoRepository;
    @Mock private PedidoItemFiscalSnapshotRepository snapshotRepository;
    @Mock private CadastroServiceClient cadastroServiceClient;
    @Mock private EmissaoFiscalClient emissaoFiscalClient;

    private final List<PedidoItemFiscalSnapshot> snapshots = new ArrayList<>();

    private EmissaoFaturamentoService service;
    private Pedido pedido;
    private PedidoItem mercadoria;

    @BeforeEach
    void setUp() {
        service = spy(new EmissaoFaturamentoService(pedidoRepository, snapshotRepository, cadastroServiceClient,
                emissaoFiscalClient));
        pedido = new Pedido();
        pedido.setId(UUID.randomUUID());
        pedido.setTenantId(TENANT);
        pedido.setLastUpdatedBy(UUID.randomUUID());
        mercadoria = new PedidoItem();
        mercadoria.setTipoItem(TipoItemPedido.MERCADORIA);
    }

    private PedidoFaturadoEvent evento(PedidoItem... itens) {
        return new PedidoFaturadoEvent(pedido, List.of(itens), List.of());
    }

    @Test
    void enviaODocumentoEGuardaOIdQuandoAEmissaoAceita() {
        UUID documentoId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        doReturn(null).when(service).montarRequest(any(), any());
        when(emissaoFiscalClient.criarDocumento(any(), eq(pedido.getId().toString()), eq(TENANT), any()))
                .thenReturn(documentoId);

        service.aoFaturar(evento(mercadoria));

        assertThat(pedido.getDocumentoFiscalId()).isEqualTo(documentoId);
        assertThat(pedido.getStatusEmissao()).isEqualTo(StatusEmissaoPedido.ENVIADO);
        verify(pedidoRepository).save(pedido);
    }

    @Test
    void falhaNoEnvioViraFalhaEnvioSemPropagarExcecao() {
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        doReturn(null).when(service).montarRequest(any(), any());
        when(emissaoFiscalClient.criarDocumento(any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("emissão fora do ar"));

        service.aoFaturar(evento(mercadoria));

        assertThat(pedido.getDocumentoFiscalId()).isNull();
        assertThat(pedido.getStatusEmissao()).isEqualTo(StatusEmissaoPedido.FALHA_ENVIO);
        assertThat(pedido.getMensagemEmissao()).isEqualTo("emissão fora do ar");
        verify(pedidoRepository).save(pedido);
    }

    @Test
    void reenviaANfeQueFicouEmFalhaDeEnvioComAMesmaChaveDeIdempotencia() {
        UUID documentoId = UUID.randomUUID();
        pedido.setStatusEmissao(StatusEmissaoPedido.FALHA_ENVIO);
        pedido.setMensagemEmissao("emissão fora do ar");
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);
        doReturn(null).when(service).montarRequest(any(), any());
        // a chave é a do envio original (id do pedido): reenviar nunca abre uma segunda nota
        when(emissaoFiscalClient.criarDocumento(any(), eq(pedido.getId().toString()), eq(TENANT), any()))
                .thenReturn(documentoId);

        service.reenviar(pedido.getId(), TENANT, UUID.randomUUID(), List.of(mercadoria));

        assertThat(pedido.getStatusEmissao()).isEqualTo(StatusEmissaoPedido.ENVIADO);
        assertThat(pedido.getDocumentoFiscalId()).isEqualTo(documentoId);
        assertThat(pedido.getMensagemEmissao()).isNull();
    }

    @Test
    void reenviarNaoTocaNaNotaQueJaFoiEnviada() {
        pedido.setStatusEmissao(StatusEmissaoPedido.ENVIADO);
        pedido.setStatusEmissaoNfse(StatusEmissaoPedido.FALHA_ENVIO);
        PedidoItem servico = new PedidoItem();
        servico.setTipoItem(TipoItemPedido.SERVICO);
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);
        doReturn(null).when(service).montarNfseRequest(any(), any());
        when(emissaoFiscalClient.criarNfse(any(), eq(pedido.getId() + "-nfse"), eq(TENANT), any()))
                .thenReturn(UUID.randomUUID());

        service.reenviar(pedido.getId(), TENANT, UUID.randomUUID(), List.of(mercadoria, servico));

        // NF-e já ENVIADA não é reenviada (duplicaria); só a NFS-e que falhou
        verify(emissaoFiscalClient, never()).criarDocumento(any(), any(), any(), any());
        assertThat(pedido.getStatusEmissaoNfse()).isEqualTo(StatusEmissaoPedido.ENVIADO);
    }

    @Test
    void reenviarSemNenhumaFalhaLancaConflito() {
        pedido.setStatusEmissao(StatusEmissaoPedido.ENVIADO);
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.reenviar(pedido.getId(), TENANT, UUID.randomUUID(), List.of(mercadoria)))
                .isInstanceOf(BusinessException.class)
                .hasMessage(Constants.PEDIDO_SEM_FALHA_DE_ENVIO);
        verify(emissaoFiscalClient, never()).criarDocumento(any(), any(), any(), any());
    }

    @Test
    void pedidoSemItemFaturavelNaoDisparaEmissao() {
        service.aoFaturar(evento());

        verify(emissaoFiscalClient, never()).criarDocumento(any(), any(), any(), any());
        verify(emissaoFiscalClient, never()).criarNfse(any(), any(), any(), any());
        verify(pedidoRepository, never()).save(any());
    }

    // ---- NFS-e (fatia 3.7) ----

    @Test
    void pedidoSoDeServicoEnviaANfseEGuardaOIdNasColunasProprias() {
        UUID nfseId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        doReturn(null).when(service).montarNfseRequest(any(), any());
        when(emissaoFiscalClient.criarNfse(any(), eq(pedido.getId() + "-nfse"), eq(TENANT), any())).thenReturn(nfseId);

        service.aoFaturar(evento(servicoItem(new BigDecimal("100.00"))));

        assertThat(pedido.getDocumentoFiscalNfseId()).isEqualTo(nfseId);
        assertThat(pedido.getStatusEmissaoNfse()).isEqualTo(StatusEmissaoPedido.ENVIADO);
        assertThat(pedido.getDocumentoFiscalId()).isNull();
        assertThat(pedido.getStatusEmissao()).isNull();
        verify(emissaoFiscalClient, never()).criarDocumento(any(), any(), any(), any());
        verify(pedidoRepository).save(pedido);
    }

    @Test
    void pedidoMistoEmiteNfeENfseSemUmaSobrescreverAOutra() {
        UUID nfeId = UUID.randomUUID();
        UUID nfseId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        doReturn(null).when(service).montarRequest(any(), any());
        doReturn(null).when(service).montarNfseRequest(any(), any());
        when(emissaoFiscalClient.criarDocumento(any(), any(), any(), any())).thenReturn(nfeId);
        when(emissaoFiscalClient.criarNfse(any(), any(), any(), any())).thenReturn(nfseId);

        service.aoFaturar(evento(mercadoria, servicoItem(new BigDecimal("100.00"))));

        assertThat(pedido.getDocumentoFiscalId()).isEqualTo(nfeId);
        assertThat(pedido.getDocumentoFiscalNfseId()).isEqualTo(nfseId);
        verify(pedidoRepository).save(pedido);
    }

    @Test
    void falhaNaNfseViraFalhaEnvioSemDerrubarANfe() {
        UUID nfeId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT)).thenReturn(Optional.of(pedido));
        doReturn(null).when(service).montarRequest(any(), any());
        doReturn(null).when(service).montarNfseRequest(any(), any());
        when(emissaoFiscalClient.criarDocumento(any(), any(), any(), any())).thenReturn(nfeId);
        when(emissaoFiscalClient.criarNfse(any(), any(), any(), any())).thenThrow(new IllegalStateException("nfse fora do ar"));

        service.aoFaturar(evento(mercadoria, servicoItem(new BigDecimal("100.00"))));

        assertThat(pedido.getStatusEmissao()).isEqualTo(StatusEmissaoPedido.ENVIADO);
        assertThat(pedido.getStatusEmissaoNfse()).isEqualTo(StatusEmissaoPedido.FALHA_ENVIO);
        assertThat(pedido.getMensagemEmissaoNfse()).isEqualTo("nfse fora do ar");
        assertThat(pedido.getDocumentoFiscalNfseId()).isNull();
    }

    @Test
    void montaANfseDeUmEmitenteDoSimplesSemAliquotaESomandoOsItens() {
        prepararMontagem("1");
        PedidoItem a = servicoItem(new BigDecimal("100.00"));
        PedidoItem b = servicoItem(new BigDecimal("50.50"));
        prepararItem(a, "010101", "Consultoria", null, null);
        prepararItem(b, "010101", "Suporte", null, null);

        var req = service.montarNfseRequest(pedido, List.of(a, b));

        assertThat(req.valores().valorServico()).isEqualByComparingTo("150.50");
        assertThat(req.valores().aliquotaIssqn()).isNull();
        assertThat(req.valores().tipoRetencaoIssqn()).isEqualTo("1");
        assertThat(req.valores().tributacaoIssqn()).isEqualTo("1");
        assertThat(req.prestador().opcaoSimplesNacional()).isEqualTo("3");
        assertThat(req.prestador().regimeApuracaoSimples()).isEqualTo("1");
        assertThat(req.servico().codigoTributacaoNacional()).isEqualTo("010101");
        assertThat(req.servico().descricao()).isEqualTo("Consultoria; Suporte");
        assertThat(req.servico().municipioPrestacao()).isEqualTo("3104007");
        assertThat(req.prestador().endereco().codigoMunicipio()).isEqualTo("3104007");
        assertThat(req.prestador().inscricaoMunicipal()).isEqualTo("12345");
        assertThat(req.tomador().documento()).isEqualTo("11222333000181");
        assertThat(req.ambiente()).isEqualTo("HOMOLOGACAO");
        assertThat(req.serie()).isEqualTo("1");
    }

    @Test
    void ambienteGravadoNaPlataformaVenceOPadraoDoServico() {
        prepararMontagem("1");
        PedidoItem item = servicoItem(new BigDecimal("100.00"));
        prepararItem(item, "010101", "Consultoria", null, null);
        when(emissaoFiscalClient.ambiente(any(), any())).thenReturn(java.util.Optional.of("PRODUCAO"));

        assertThat(service.montarNfseRequest(pedido, List.of(item)).ambiente()).isEqualTo("PRODUCAO");
    }

    @Test
    void foraDoSimplesUsaAAliquotaEfetivaEMarcaRetencaoQuandoHa() {
        prepararMontagem("3");
        PedidoItem item = servicoItem(new BigDecimal("200.00"));
        prepararItem(item, "010101", "Consultoria", new BigDecimal("10.00"), new BigDecimal("10.00"));

        var req = service.montarNfseRequest(pedido, List.of(item));

        assertThat(req.prestador().opcaoSimplesNacional()).isEqualTo("1");
        assertThat(req.prestador().regimeApuracaoSimples()).isNull();
        assertThat(req.valores().aliquotaIssqn()).isEqualByComparingTo("5.00");
        assertThat(req.valores().tipoRetencaoIssqn()).isEqualTo("2");
    }

    @Test
    void servicosDeCodigosDiferentesNaoViramUmaNotaSo() {
        prepararMontagem("1");
        PedidoItem a = servicoItem(new BigDecimal("100.00"));
        PedidoItem b = servicoItem(new BigDecimal("100.00"));
        prepararItem(a, "010101", "Consultoria", null, null);
        prepararItem(b, "080101", "Treinamento", null, null);

        assertThatThrownBy(() -> service.montarNfseRequest(pedido, List.of(a, b)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(Constants.EMISSAO_NFSE_ERRO_SERVICOS_DISTINTOS);
    }

    @Test
    void servicoSemCodigoDeTributacaoNacionalFalhaComONomeDoServico() {
        prepararMontagem("1");
        PedidoItem item = servicoItem(new BigDecimal("100.00"));
        prepararItem(item, null, "Consultoria", null, null);

        assertThatThrownBy(() -> service.montarNfseRequest(pedido, List.of(item)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(Constants.EMISSAO_NFSE_ERRO_SEM_CODIGO_TRIBUTACAO.formatted("Consultoria"));
    }

    @Test
    void regimeTributarioNaoSuportadoFalhaAntesDeConsultarOCliente() {
        prepararMontagem("2");

        assertThatThrownBy(() -> service.montarNfseRequest(pedido, List.of(servicoItem(new BigDecimal("100.00")))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(Constants.EMISSAO_NFSE_ERRO_CRT_NAO_SUPORTADO.formatted("2"));
        verify(cadastroServiceClient, never()).buscarClientePessoaId(any(), any(), any());
    }

    // ---- apoio ----

    private static PedidoItem servicoItem(BigDecimal valorTotal) {
        PedidoItem item = new PedidoItem();
        item.setId(UUID.randomUUID());
        item.setProdutoId(UUID.randomUUID());
        item.setTipoItem(TipoItemPedido.SERVICO);
        item.setValorTotal(valorTotal);
        return item;
    }

    /** Emitente (com o CRT dado), cliente/tomador, snapshots e as configurações {@code @Value} do serviço. */
    private void prepararMontagem(String crt) {
        ReflectionTestUtils.setField(service, "ambiente", "HOMOLOGACAO");
        ReflectionTestUtils.setField(service, "serie", "1");
        pedido.setClienteId(UUID.randomUUID());
        var endereco = new CadastroServiceClient.EnderecoEmissaoRef("Rua das Flores", "100", null, "Centro",
                "3104007", "Arcos", "MG", "35588000");
        when(cadastroServiceClient.buscarEmitenteEmissao(any(), any(), any(), any())).thenReturn(new CadastroServiceClient.EmitenteEmissaoRef(
                UUID.randomUUID(), "40152424000196", "ARCOS TECNOLOGIA LTDA", null, null, " 12345 ", crt, endereco));
        lenient().when(cadastroServiceClient.buscarClientePessoaId(any(), any(), any())).thenReturn(UUID.randomUUID());
        lenient().when(cadastroServiceClient.buscarDestinatarioEmissao(any(), any(), any())).thenReturn(
                new CadastroServiceClient.DestinatarioEmissaoRef("11222333000181", "CLIENTE EXEMPLO LTDA", "1", null, endereco));
        lenient().when(snapshotRepository.findAllByPedidoItemIn(any())).thenAnswer(inv -> {
            List<PedidoItem> pedidos = inv.getArgument(0);
            return snapshots.stream().filter(s -> pedidos.contains(s.getPedidoItem())).toList();
        });
    }

    /** Snapshot v1 do item (com o ISS dado) e o produto com o cTribNac dado. */
    private void prepararItem(PedidoItem item, String codigoTributacao, String nome, BigDecimal valorIss,
                              BigDecimal valorIssRetido) {
        PedidoItemFiscalSnapshot snapshot = new PedidoItemFiscalSnapshot();
        snapshot.setPedidoItem(item);
        snapshot.setValorIss(valorIss);
        snapshot.setValorIssRetido(valorIssRetido);
        snapshots.add(snapshot);
        lenient().when(cadastroServiceClient.buscarProdutoParaNota(eq(item.getProdutoId()), any(), any())).thenReturn(
                new CadastroServiceClient.ProdutoNotaRef("SKU", nome, "UN", null, null, codigoTributacao, null, null, null, null));
    }

    /** Mercadoria com snapshot v1 e produto com os dados fiscais dados (origem, cClassTrib, CST). */
    private PedidoItem prepararMercadoria(String ncm, String origem, String classTrib, String cst) {
        return prepararMercadoria(ncm, origem, classTrib, cst, null);
    }

    private PedidoItem prepararMercadoria(String ncm, String origem, String classTrib, String cst, String csosn) {
        PedidoItem item = new PedidoItem();
        item.setId(UUID.randomUUID());
        item.setProdutoId(UUID.randomUUID());
        item.setTipoItem(TipoItemPedido.MERCADORIA);
        item.setQuantidade(BigDecimal.ONE);
        item.setPrecoUnitario(new BigDecimal("100.00"));
        item.setValorTotal(new BigDecimal("100.00"));
        PedidoItemFiscalSnapshot snapshot = new PedidoItemFiscalSnapshot();
        snapshot.setPedidoItem(item);
        // PIS/COFINS cumulativo calculado pelo fiscal-service (base 100,00: 0,65% e 3,00%)
        snapshot.setCstPisCofins("01");
        snapshot.setBaseCalculoPisCofins(new BigDecimal("100.00"));
        snapshot.setPercentualPis(new BigDecimal("0.6500"));
        snapshot.setValorPis(new BigDecimal("0.65"));
        snapshot.setPercentualCofins(new BigDecimal("3.0000"));
        snapshot.setValorCofins(new BigDecimal("3.00"));
        snapshots.add(snapshot);
        lenient().when(cadastroServiceClient.buscarProdutoParaNota(eq(item.getProdutoId()), any(), any())).thenReturn(
                new CadastroServiceClient.ProdutoNotaRef("SKU", "Teclado", "UN", ncm, origem, null, null, classTrib, cst, csosn));
        return item;
    }

    @Test
    void emitenteSimplesMontaCsosnEPisCofinsZeradosSemIbsCbsNemExigirCst() {
        prepararMontagem("1");
        PedidoItem item = prepararMercadoria("84716052", "0", null, null, "102");

        var fiscal = service.montarRequest(pedido, List.of(item)).itens().get(0).fiscal();

        assertThat(fiscal.csosn()).isEqualTo("102");
        assertThat(fiscal.cstIcms()).isNull();
        assertThat(fiscal.cstIbsCbs()).isNull();
        assertThat(fiscal.cstPis()).isEqualTo(Constants.EMISSAO_CST_PIS_COFINS_SIMPLES);
        assertThat(fiscal.valorPis()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(fiscal.valorCofins()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void emitenteSimplesComProdutoSemCsosnFalhaComONomeDoProduto() {
        prepararMontagem("1");
        PedidoItem item = prepararMercadoria("84716052", "0", "000001", "000", null);

        assertThatThrownBy(() -> service.montarRequest(pedido, List.of(item)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Teclado")
                .hasMessageContaining("CSOSN");
    }

    @Test
    void montaANfeComOsDadosFiscaisDoProdutoESemMascaraNoNcmENoDestinatario() {
        prepararMontagem("3");
        var enderecoComMascara = new CadastroServiceClient.EnderecoEmissaoRef("Rua E", "19", null, "Vila Calcita",
                "3104205", "Arcos", "MG", "35600-351");
        lenient().when(cadastroServiceClient.buscarDestinatarioEmissao(any(), any(), any())).thenReturn(
                new CadastroServiceClient.DestinatarioEmissaoRef("40.152.424/0001-96", "CLIENTE", "9", "123.456.789",
                        enderecoComMascara));
        PedidoItem item = prepararMercadoria("8471.60.52", "0", "000001", "000");

        var req = service.montarRequest(pedido, List.of(item));

        assertThat(req.itens().get(0).ncm()).isEqualTo("84716052");
        assertThat(req.itens().get(0).origem()).isEqualTo("0");
        assertThat(req.itens().get(0).fiscal().cstIbsCbs()).isEqualTo("000");
        assertThat(req.itens().get(0).fiscal().cClassTrib()).isEqualTo("000001");
        // PIS/COFINS saem do snapshot, não de alíquota fixa da emissão
        var fiscal = req.itens().get(0).fiscal();
        assertThat(fiscal.cstPis()).isEqualTo("01");
        assertThat(fiscal.cstCofins()).isEqualTo("01");
        assertThat(fiscal.baseCalculoPis()).isEqualByComparingTo("100.00");
        assertThat(fiscal.valorPis()).isEqualByComparingTo("0.65");
        assertThat(fiscal.valorCofins()).isEqualByComparingTo("3.00");
        assertThat(req.destinatario().documento()).isEqualTo("40152424000196");
        assertThat(req.destinatario().inscricaoEstadual()).isEqualTo("123456789");
        assertThat(req.destinatario().endereco().cep()).isEqualTo("35600351");
    }

    @Test
    void snapshotSemPisCofinsBloqueiaANotaEmRegimeNormalEmVezDeInventarTributo() {
        prepararMontagem("3");
        PedidoItem item = prepararMercadoria("84716052", "0", "000001", "000");
        snapshots.get(snapshots.size() - 1).setCstPisCofins(null);

        assertThatThrownBy(() -> service.montarRequest(pedido, List.of(item)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Teclado")
                .hasMessageContaining("PIS/COFINS");
    }

    @Test
    void emiteComAVersaoMaisRecenteDoSnapshotQuandoOReenvioRecalculou() {
        prepararMontagem("3");
        PedidoItem item = prepararMercadoria("84716052", "0", "000001", "000");
        // v1 do faturamento sem PIS/COFINS; v2 do recálculo no reenvio com PIS/COFINS
        PedidoItemFiscalSnapshot v1 = snapshots.get(snapshots.size() - 1);
        v1.setVersao(1);
        v1.setCstPisCofins(null);
        PedidoItemFiscalSnapshot v2 = new PedidoItemFiscalSnapshot();
        v2.setPedidoItem(item);
        v2.setVersao(2);
        v2.setCstPisCofins("01");
        v2.setBaseCalculoPisCofins(new BigDecimal("82.00"));
        v2.setPercentualPis(new BigDecimal("0.6500"));
        v2.setValorPis(new BigDecimal("0.53"));
        v2.setPercentualCofins(new BigDecimal("3.0000"));
        v2.setValorCofins(new BigDecimal("2.46"));
        snapshots.add(v2);

        var fiscal = service.montarRequest(pedido, List.of(item)).itens().get(0).fiscal();

        assertThat(fiscal.cstPis()).isEqualTo("01");
        assertThat(fiscal.baseCalculoPis()).isEqualByComparingTo("82.00");
        assertThat(fiscal.valorPis()).isEqualByComparingTo("0.53");
        assertThat(fiscal.valorCofins()).isEqualByComparingTo("2.46");
    }

    @Test
    void produtoSemOrigemNaoEmiteComOrigemPadraoEFalhaComONomeDoProduto() {
        prepararMontagem("3");
        PedidoItem item = prepararMercadoria("84716052", "", "000001", "000");

        assertThatThrownBy(() -> service.montarRequest(pedido, List.of(item)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Teclado")
                .hasMessageContaining("origem");
    }

    @Test
    void produtoSemCstOuClassTribFalhaAntesDeEmitir() {
        prepararMontagem("3");
        PedidoItem semCst = prepararMercadoria("84716052", "0", "000001", null);
        PedidoItem semClassTrib = prepararMercadoria("84716052", "0", null, "000");

        assertThatThrownBy(() -> service.montarRequest(pedido, List.of(semCst)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("CST do IBS/CBS");
        assertThatThrownBy(() -> service.montarRequest(pedido, List.of(semClassTrib)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("cClassTrib");
    }
}
