package com.l.erp.operacoesservice.services.vendas;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.operacoesservice.domain.estoque.enumerators.OrigemMovimentoEstoque;
import com.l.erp.operacoesservice.domain.estoque.enumerators.TipoMovimentoEstoque;
import com.l.erp.operacoesservice.domain.vendas.Pedido;
import com.l.erp.operacoesservice.domain.vendas.PedidoItem;
import com.l.erp.operacoesservice.domain.vendas.enumerators.ModalidadeFrete;
import com.l.erp.operacoesservice.domain.vendas.enumerators.StatusPedido;
import com.l.erp.operacoesservice.domain.vendas.enumerators.TipoItemPedido;
import com.l.erp.operacoesservice.infra.client.CadastroServiceClient;
import com.l.erp.operacoesservice.infra.client.FiscalServiceClient;
import com.l.erp.operacoesservice.repository.vendas.PedidoItemFiscalSnapshotRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoItemRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoStatusHistoricoRepository;
import com.l.erp.operacoesservice.services.estoque.EstoqueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private PedidoItemRepository pedidoItemRepository;
    @Mock
    private PedidoStatusHistoricoRepository pedidoStatusHistoricoRepository;
    @Mock
    private PedidoItemFiscalSnapshotRepository pedidoItemFiscalSnapshotRepository;
    @Mock
    private PedidoNumeroService pedidoNumeroService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private CadastroServiceClient cadastroServiceClient;
    @Mock
    private FiscalServiceClient fiscalServiceClient;
    @Mock
    private EstoqueService estoqueService;

    @InjectMocks
    private PedidoService pedidoService;

    private static final Long TENANT_ID = 1L;
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID CLIENTE_ID = UUID.randomUUID();

    /** Padrão: tudo válido. Confirmação e expedição revalidam cadastros; quem testa o contrário sobrescreve. */
    @BeforeEach
    void cadastrosValidos() {
        lenient().when(cadastroServiceClient.validarReferencias(any(), any(), any())).thenReturn(
                new CadastroServiceClient.Referencias(
                        List.of(new CadastroServiceClient.ClienteReferencia(CLIENTE_ID, true)), List.of(), List.of()));
    }

    private PedidoItem item(BigDecimal quantidade, BigDecimal precoUnitario) {
        return PedidoItem.builder()
                .produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.MERCADORIA)
                .quantidade(quantidade)
                .precoUnitario(precoUnitario)
                .build();
    }

    /** criarOrcamento/atualizar validam cliente e produtos em lote no cadastro-service. */
    private void stubTipoMercadoria(UUID produtoId) {
        stubReferencias(produtoId, true, true);
    }

    private void stubReferencias(UUID produtoId, boolean clienteAtivo, boolean produtoAtivo) {
        stubReferencias(produtoId, clienteAtivo,
                new CadastroServiceClient.ProdutoReferencia(produtoId, produtoAtivo, "MERCADORIA", "Produto Teste", null),
                List.of());
    }

    private void stubReferencias(UUID produtoId, boolean clienteAtivo,
                                 CadastroServiceClient.ProdutoReferencia produto, List<String> invalidas) {
        when(cadastroServiceClient.validarReferencias(new CadastroServiceClient.ReferenciasRequest(
                List.of(CLIENTE_ID), List.of(produtoId), null, null, null, null), TENANT_ID, USER_ID))
                .thenReturn(new CadastroServiceClient.Referencias(
                        List.of(new CadastroServiceClient.ClienteReferencia(CLIENTE_ID, clienteAtivo)),
                        List.of(produto), invalidas));
    }

    @Test
    void deveLancarAoCriarOrcamentoComServicoSemCodigoDeServico() {
        PedidoItem item = item(BigDecimal.ONE, BigDecimal.TEN);
        stubReferencias(item.getProdutoId(), true,
                new CadastroServiceClient.ProdutoReferencia(item.getProdutoId(), true, "SERVICO", "Consultoria", " "),
                List.of());

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(item), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Consultoria");
    }

    @Test
    void deveLancarAoCriarOrcamentoComReferenciaInvalida() {
        PedidoItem item = item(BigDecimal.ONE, BigDecimal.TEN);
        stubReferencias(item.getProdutoId(), true,
                new CadastroServiceClient.ProdutoReferencia(item.getProdutoId(), true, "MERCADORIA", "Produto Teste", null),
                List.of("Vendedor"));

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(item), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Vendedor");
    }

    @Test
    void deveLancarAoCriarOrcamentoComClienteInativo() {
        PedidoItem item = item(BigDecimal.ONE, BigDecimal.TEN);
        stubReferencias(item.getProdutoId(), false, true);

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(item), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cliente inativo");
    }

    /**
     * ponytail: tenantId vem de BaseTenantEntity (campo herdado) — Lombok {@code @Builder} não
     * inclui campos de superclasse no builder gerado, só {@code @SuperBuilder} faria isso (não usado
     * neste domínio). Setter pós-build é o mesmo padrão que o próprio PedidoService usa em produção.
     */
    private Pedido pedidoComTenant(Pedido pedido) {
        pedido.setTenantId(TENANT_ID);
        return pedido;
    }

    // ---------------------------------------------------------------- criarOrcamento

    @Test
    void deveLancarSeNaoHaItens() {
        assertThatThrownBy(() -> pedidoService.criarOrcamento(Pedido.builder().build(), List.of(), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveLancarSeItemSemPrecoUnitarioEMotorNaoResolve() {
        PedidoItem semPreco = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.MERCADORIA).quantidade(BigDecimal.ONE).build();
        stubTipoMercadoria(semPreco.getProdutoId());
        when(cadastroServiceClient.resolverPreco(semPreco.getProdutoId(), CLIENTE_ID, TENANT_ID, USER_ID))
                .thenReturn(null);
        when(cadastroServiceClient.buscarProduto(semPreco.getProdutoId(), TENANT_ID, USER_ID))
                .thenReturn(new CadastroServiceClient.ProdutoRef("MERCADORIA", null, true, null, null, "Parafuso Sextavado"));

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(semPreco), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("preço vigente")
                .hasMessageContaining("Parafuso Sextavado")
                .hasMessageNotContaining(semPreco.getProdutoId().toString());
    }

    @Test
    void deveResolverPrecoViaMotorQuandoPrecoUnitarioOmitido() {
        UUID tabelaPrecoId = UUID.randomUUID();
        PedidoItem semPreco = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.MERCADORIA).quantidade(new BigDecimal("2")).build();
        stubTipoMercadoria(semPreco.getProdutoId());
        when(cadastroServiceClient.resolverPreco(semPreco.getProdutoId(), CLIENTE_ID, TENANT_ID, USER_ID))
                .thenReturn(new CadastroServiceClient.PrecoResolvidoRef(tabelaPrecoId, "CLIENTE", new BigDecimal("15.00")));
        when(pedidoNumeroService.proximoNumero(TENANT_ID)).thenReturn(1L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        Pedido salvo = pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(semPreco), TENANT_ID, USER_ID);

        assertThat(semPreco.getPrecoManual()).isFalse();
        assertThat(semPreco.getPrecoUnitario()).isEqualByComparingTo("15.00");
        assertThat(semPreco.getPrecoTabela()).isEqualByComparingTo("15.00");
        assertThat(semPreco.getTabelaPrecoId()).isEqualTo(tabelaPrecoId);
        assertThat(semPreco.getOrigemPreco()).isEqualTo("CLIENTE");
        assertThat(semPreco.getValorTotal()).isEqualByComparingTo("30.00");
        assertThat(salvo.getValorTotal()).isEqualByComparingTo("30.00");
    }

    @Test
    void deveLancarSeProdutoDuplicadoNosItens() {
        UUID produtoId = UUID.randomUUID();
        PedidoItem item1 = PedidoItem.builder().produtoId(produtoId).quantidade(BigDecimal.ONE)
                .precoUnitario(BigDecimal.TEN).build();
        PedidoItem item2 = PedidoItem.builder().produtoId(produtoId).quantidade(BigDecimal.ONE)
                .precoUnitario(BigDecimal.TEN).build();
        stubTipoMercadoria(produtoId);

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(item1, item2), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveAceitarPrecoManualECalcularTotais() {
        PedidoItem item = item(new BigDecimal("2"), new BigDecimal("10.00"));
        Pedido pedido = Pedido.builder().clienteId(CLIENTE_ID).build();
        stubTipoMercadoria(item.getProdutoId());
        when(pedidoNumeroService.proximoNumero(TENANT_ID)).thenReturn(1L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        Pedido salvo = pedidoService.criarOrcamento(pedido, List.of(item), TENANT_ID, USER_ID);

        assertThat(item.getPrecoManual()).isTrue();
        assertThat(item.getValorTotal()).isEqualByComparingTo("20.00");
        assertThat(salvo.getStatus()).isEqualTo(StatusPedido.ORCAMENTO);
        assertThat(salvo.getValorTotal()).isEqualByComparingTo("20.00");
        assertThat(salvo.getNumero()).isEqualTo(1L);
    }

    // ---------------------------------------------------------------- confirmar (§7, limite de crédito)

    private Pedido pedidoParaConfirmar(BigDecimal valorTotal) {
        return pedidoComTenant(Pedido.builder()
                .id(UUID.randomUUID())
                .clienteId(CLIENTE_ID)
                .status(StatusPedido.ORCAMENTO)
                .condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(valorTotal)
                .build());
    }

    @Test
    void deveLancarNaConfirmacaoSeOrigemInvalida() {
        Pedido pedido = pedidoParaConfirmar(BigDecimal.TEN);
        pedido.setStatus(StatusPedido.FATURADO);
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveConfirmarSemLimiteDefinido() {
        Pedido pedido = pedidoParaConfirmar(new BigDecimal("100.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(cadastroServiceClient.buscarLimiteCredito(CLIENTE_ID, TENANT_ID, USER_ID)).thenReturn(null);
        when(pedidoRepository.somaValorTotalPorStatus(eq(TENANT_ID), eq(CLIENTE_ID), anyCollection(), eq(pedido.getId())))
                .thenReturn(BigDecimal.ZERO);

        Pedido resultado = pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, false);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    void deveConfirmarDentroDoLimite() {
        Pedido pedido = pedidoParaConfirmar(new BigDecimal("100.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(cadastroServiceClient.buscarLimiteCredito(CLIENTE_ID, TENANT_ID, USER_ID)).thenReturn(new BigDecimal("500.00"));
        when(pedidoRepository.somaValorTotalPorStatus(eq(TENANT_ID), eq(CLIENTE_ID), anyCollection(), eq(pedido.getId())))
                .thenReturn(BigDecimal.ZERO);

        Pedido resultado = pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, false);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    void deveBloquearPorCreditoQuandoEstouraLimiteSemPermissaoDeBypass() {
        Pedido pedido = pedidoParaConfirmar(new BigDecimal("600.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(cadastroServiceClient.buscarLimiteCredito(CLIENTE_ID, TENANT_ID, USER_ID)).thenReturn(new BigDecimal("500.00"));
        when(pedidoRepository.somaValorTotalPorStatus(eq(TENANT_ID), eq(CLIENTE_ID), anyCollection(), eq(pedido.getId())))
                .thenReturn(BigDecimal.ZERO);

        Pedido resultado = pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, false);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.BLOQUEADO_CREDITO);
    }

    @Test
    void deveConfirmarComBypassMesmoEstourandoLimite() {
        Pedido pedido = pedidoParaConfirmar(new BigDecimal("600.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(cadastroServiceClient.buscarLimiteCredito(CLIENTE_ID, TENANT_ID, USER_ID)).thenReturn(new BigDecimal("500.00"));
        when(pedidoRepository.somaValorTotalPorStatus(eq(TENANT_ID), eq(CLIENTE_ID), anyCollection(), eq(pedido.getId())))
                .thenReturn(BigDecimal.ZERO);

        Pedido resultado = pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, true);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    void exposicaoDeveSomarPedidosLocaisJaConfirmadosOuExpedidos() {
        // pedido novo de 100 + 450 já expostos em outros pedidos do cliente = 550 > limite 500 → bloqueia
        Pedido pedido = pedidoParaConfirmar(new BigDecimal("100.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(cadastroServiceClient.buscarLimiteCredito(CLIENTE_ID, TENANT_ID, USER_ID)).thenReturn(new BigDecimal("500.00"));
        when(pedidoRepository.somaValorTotalPorStatus(eq(TENANT_ID), eq(CLIENTE_ID), anyCollection(), eq(pedido.getId())))
                .thenReturn(new BigDecimal("450.00"));

        Pedido resultado = pedidoService.confirmar(pedido.getId(), TENANT_ID, USER_ID, false);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.BLOQUEADO_CREDITO);
    }

    // ---------------------------------------------------------------- reabrir / expedir / cancelar

    @Test
    void deveReabrirDeBloqueadoCreditoParaOrcamento() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.BLOQUEADO_CREDITO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        Pedido resultado = pedidoService.reabrir(pedido.getId(), TENANT_ID, USER_ID);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.ORCAMENTO);
    }

    @Test
    void deveExpedirComDepositoInformado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).valorItens(new BigDecimal("100.00"))
                .valorDesconto(BigDecimal.ZERO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId()))
                .thenReturn(List.of(item(BigDecimal.ONE, BigDecimal.TEN)));

        Pedido resultado = pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, UUID.randomUUID(), null,
                null, ModalidadeFrete.SEM_FRETE);

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.EXPEDIDO);
        assertThat(resultado.getValorTotal()).isEqualByComparingTo("100.00");
        // spec/modulos/estoque/estoque.md §8.2: expedição de pedido só-mercadoria baixa estoque 1x (SAIDA_VENDA).
        verify(estoqueService, times(1)).registrarMovimento(any());
    }

    @Test
    void deveExpedirPedidoMistoEEnviarSoLinhasMercadoriaAoEstoque() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).valorItens(new BigDecimal("110.00"))
                .valorDesconto(BigDecimal.ZERO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem mercadoria = item(BigDecimal.ONE, BigDecimal.TEN);
        PedidoItem servico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(BigDecimal.TEN).build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(mercadoria, servico));
        UUID depositoId = UUID.randomUUID();

        pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, depositoId, null, null, ModalidadeFrete.SEM_FRETE);

        ArgumentCaptor<EstoqueService.MovimentoRequisicao> captor =
                ArgumentCaptor.forClass(EstoqueService.MovimentoRequisicao.class);
        verify(estoqueService).registrarMovimento(captor.capture());
        EstoqueService.MovimentoRequisicao req = captor.getValue();
        assertThat(req.tipo()).isEqualTo(TipoMovimentoEstoque.SAIDA_VENDA);
        assertThat(req.origemTipo()).isEqualTo(OrigemMovimentoEstoque.PEDIDO_VENDA);
        assertThat(req.origemId()).isEqualTo(pedido.getId());
        assertThat(req.depositoId()).isEqualTo(depositoId);
        // RN-EST-01: item SERVICO nunca entra na linha de movimento de estoque.
        assertThat(req.linhas()).extracting(EstoqueService.MovimentoRequisicao.Linha::produtoId)
                .containsExactly(mercadoria.getProdutoId());
    }

    @Test
    void expedicaoDevePropagarExcecaoDoEstoqueQuandoRegistrarMovimentoFalha() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).valorItens(new BigDecimal("100.00"))
                .valorDesconto(BigDecimal.ZERO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId()))
                .thenReturn(List.of(item(BigDecimal.ONE, BigDecimal.TEN)));
        doThrow(new BusinessException("saldo insuficiente")).when(estoqueService).registrarMovimento(any());

        // ponytail: o rollback do UPDATE de status (pedido não fica EXPEDIDO no banco) é garantia do
        // @Transactional/JPA, não observável num teste unitário com repositórios mockados — aqui só
        // se prova que a exceção do EstoqueService propaga e interrompe o fluxo de expedir().
        assertThatThrownBy(() -> pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, UUID.randomUUID(), null,
                null, ModalidadeFrete.SEM_FRETE))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveLancarNaExpedicaoSemDeposito() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId()))
                .thenReturn(List.of(item(BigDecimal.ONE, BigDecimal.TEN)));

        assertThatThrownBy(() -> pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, null, null,
                null, ModalidadeFrete.SEM_FRETE))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(estoqueService);
    }

    @Test
    void deveLancarNaExpedicaoComFreteSemTransportadora() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId()))
                .thenReturn(List.of(item(BigDecimal.ONE, BigDecimal.TEN)));

        assertThatThrownBy(() -> pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, UUID.randomUUID(), null,
                BigDecimal.TEN, ModalidadeFrete.CIF))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(estoqueService);
    }

    @Test
    void deveLancarNoCancelamentoSemMotivo() {
        assertThatThrownBy(() -> pedidoService.cancelar(UUID.randomUUID(), TENANT_ID, USER_ID, " "))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveLancarAoCancelarPedidoJaFaturado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.FATURADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> pedidoService.cancelar(pedido.getId(), TENANT_ID, USER_ID, "desistência"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveCancelarOrcamento() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.ORCAMENTO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        Pedido resultado = pedidoService.cancelar(pedido.getId(), TENANT_ID, USER_ID, "desistência");

        assertThat(resultado.getStatus()).isEqualTo(StatusPedido.CANCELADO);
        assertThat(resultado.getMotivoCancelamento()).isEqualTo("desistência");
        // spec/modulos/estoque/estoque.md §8.2: cancelamento de pedido que nunca expediu não mexe em estoque.
        verifyNoInteractions(estoqueService);
    }

    @Test
    void naoDeveChamarEstoqueAoCancelarPedidoConfirmado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        pedidoService.cancelar(pedido.getId(), TENANT_ID, USER_ID, "desistência");

        // guarda é statusAnterior == EXPEDIDO; CONFIRMADO (como ORCAMENTO/BLOQUEADO_CREDITO) nunca dispara estorno.
        verifyNoInteractions(estoqueService);
    }

    @Test
    void deveEstornarEstoqueAoCancelarPedidoExpedido() {
        UUID depositoId = UUID.randomUUID();
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.EXPEDIDO).depositoId(depositoId).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem mercadoria = item(BigDecimal.ONE, BigDecimal.TEN);
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(mercadoria));

        pedidoService.cancelar(pedido.getId(), TENANT_ID, USER_ID, "desistência");

        ArgumentCaptor<EstoqueService.MovimentoRequisicao> captor =
                ArgumentCaptor.forClass(EstoqueService.MovimentoRequisicao.class);
        verify(estoqueService).registrarMovimento(captor.capture());
        EstoqueService.MovimentoRequisicao req = captor.getValue();
        assertThat(req.tipo()).isEqualTo(TipoMovimentoEstoque.ESTORNO_SAIDA_VENDA);
        assertThat(req.origemTipo()).isEqualTo(OrigemMovimentoEstoque.PEDIDO_VENDA);
        assertThat(req.depositoId()).isEqualTo(depositoId);
        assertThat(req.linhas()).extracting(EstoqueService.MovimentoRequisicao.Linha::produtoId)
                .containsExactly(mercadoria.getProdutoId());
    }

    @Test
    void naoDeveChamarEstoqueAoCancelarExpedidoSemItensMercadoria() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.EXPEDIDO).depositoId(UUID.randomUUID()).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem servico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(BigDecimal.TEN).build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(servico));

        pedidoService.cancelar(pedido.getId(), TENANT_ID, USER_ID, "desistência");

        verifyNoInteractions(estoqueService);
    }

    // ---------------------------------------------------------------- faturar (§8, parcelas)

    @Test
    void deveLancarSePercentualDasParcelasNaoSoma100() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.EXPEDIDO).condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(new BigDecimal("100.00")).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        List<PedidoService.ParcelaDefinicao> parcelas = List.of(
                new PedidoService.ParcelaDefinicao(1, 0, new BigDecimal("50"), "BOLETO"));
        when(cadastroServiceClient.buscarParcelas(pedido.getCondicaoPagamentoId(), TENANT_ID, USER_ID))
                .thenReturn(parcelas);

        assertThatThrownBy(() -> pedidoService.faturar(pedido.getId(), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveFaturarERetornarParcelasComSomaExata() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.EXPEDIDO).condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(new BigDecimal("100.00")).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        List<PedidoService.ParcelaDefinicao> definicoes = List.of(
                new PedidoService.ParcelaDefinicao(1, 30, new BigDecimal("33.33"), "BOLETO"),
                new PedidoService.ParcelaDefinicao(2, 60, new BigDecimal("33.33"), "BOLETO"),
                new PedidoService.ParcelaDefinicao(3, 90, new BigDecimal("33.34"), "BOLETO"));
        when(cadastroServiceClient.buscarParcelas(pedido.getCondicaoPagamentoId(), TENANT_ID, USER_ID))
                .thenReturn(definicoes);

        PedidoService.FaturamentoResultado resultado = pedidoService.faturar(pedido.getId(), TENANT_ID, USER_ID);

        assertThat(resultado.pedido().getStatus()).isEqualTo(StatusPedido.FATURADO);
        BigDecimal soma = resultado.parcelas().stream().map(PedidoService.ParcelaFaturamento::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo("100.00");
        assertThat(resultado.parcelas().get(2).dataVencimento())
                .isEqualTo(LocalDate.now().plusDays(90));
    }

    @Test
    void calcularParcelas_arredondamentoSempreSomaExatoMesmoComDizimaPeriodica() {
        List<PedidoService.ParcelaDefinicao> definicoes = List.of(
                new PedidoService.ParcelaDefinicao(1, 0, new BigDecimal("33.33"), "PIX"),
                new PedidoService.ParcelaDefinicao(2, 0, new BigDecimal("33.33"), "PIX"),
                new PedidoService.ParcelaDefinicao(3, 0, new BigDecimal("33.34"), "PIX"));

        List<PedidoService.ParcelaFaturamento> parcelas =
                PedidoService.calcularParcelas(new BigDecimal("10.00"), LocalDate.now(), definicoes);

        BigDecimal soma = parcelas.stream().map(PedidoService.ParcelaFaturamento::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo("10.00");
    }

    // ---------------------------------------------------------------- venda de serviço (D3, spec/modulos/o2c-vendas/o2c-vendas.md)

    // ---------------------------------------------------------------- reenvio: recálculo do snapshot sem PIS/COFINS

    private Pedido pedidoFaturadoParaReenvio() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.FATURADO).clienteId(CLIENTE_ID).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        return pedido;
    }

    private PedidoItem itemMercadoriaComId() {
        return PedidoItem.builder().id(UUID.randomUUID()).produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.MERCADORIA).build();
    }

    private void stubEmitenteComCrt(String crt) {
        when(cadastroServiceClient.buscarEstabelecimentoEmitente(eq(TENANT_ID), eq(USER_ID), any(), any()))
                .thenReturn(new CadastroServiceClient.EstabelecimentoProprioRef(UUID.randomUUID(), crt, "SP"));
    }

    private com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot snapshotDoItem(
            PedidoItem item, Integer versao, String cstPisCofins) {
        return com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot.builder()
                .pedidoItem(item).versao(versao).cstPisCofins(cstPisCofins).build();
    }

    @Test
    @SuppressWarnings("unchecked")
    void reenvioRecalculaSnapshotSemPisCofinsEmRegimeNormalGravandoVersaoNovaEAuditando() {
        Pedido pedido = pedidoFaturadoParaReenvio();
        PedidoItem item = itemMercadoriaComId();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(item));
        stubEmitenteComCrt("REGIME_NORMAL");
        when(pedidoItemFiscalSnapshotRepository.findAllByPedidoItemIn(any()))
                .thenReturn(List.of(snapshotDoItem(item, 1, null)));
        when(fiscalServiceClient.calcularItem(any(), any(), any(), eq(TENANT_ID), any(), eq("SP"), eq("REGIME_NORMAL"), any()))
                .thenReturn(FiscalServiceClient.ResultadoFiscalItem.builder()
                        .cstPisCofins("01").valorPis(new BigDecimal("0.53")).valorCofins(new BigDecimal("2.46")).build());

        pedidoService.recalcularSnapshotsSemPisCofins(pedido.getId(), TENANT_ID, USER_ID);

        ArgumentCaptor<List<com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot>> gravados =
                ArgumentCaptor.forClass(List.class);
        verify(pedidoItemFiscalSnapshotRepository).saveAll(gravados.capture());
        assertThat(gravados.getValue()).hasSize(1);
        var novo = gravados.getValue().get(0);
        assertThat(novo.getVersao()).isEqualTo(2);
        assertThat(novo.getMotivoCorrecao()).contains("Recálculo no reenvio");
        assertThat(novo.getCstPisCofins()).isEqualTo("01");
        assertThat(novo.getValorPis()).isEqualByComparingTo("0.53");
        assertThat(novo.getCreatedBy()).isEqualTo(USER_ID);
        assertThat(novo.getTenantId()).isEqualTo(TENANT_ID);

        ArgumentCaptor<Object> evento = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(evento.capture());
        assertThat(evento.getValue()).isInstanceOf(PedidoAuditoriaEvent.class);
        assertThat(((PedidoAuditoriaEvent) evento.getValue()).acao())
                .isEqualTo(com.l.erp.common.util.Constants.AUDIT_ACAO_PEDIDO_SNAPSHOT_FISCAL_RECALCULADO);
    }

    @Test
    @SuppressWarnings("unchecked")
    void reenvioContinuaDaVersaoMaisRecenteEmVezDeRepetirAVersaoDois() {
        Pedido pedido = pedidoFaturadoParaReenvio();
        PedidoItem item = itemMercadoriaComId();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(item));
        stubEmitenteComCrt("REGIME_NORMAL");
        when(pedidoItemFiscalSnapshotRepository.findAllByPedidoItemIn(any())).thenReturn(
                List.of(snapshotDoItem(item, 2, null), snapshotDoItem(item, 1, null)));
        when(fiscalServiceClient.calcularItem(any(), any(), any(), eq(TENANT_ID), any(), any(), any(), any()))
                .thenReturn(FiscalServiceClient.ResultadoFiscalItem.builder().cstPisCofins("01").build());

        pedidoService.recalcularSnapshotsSemPisCofins(pedido.getId(), TENANT_ID, USER_ID);

        ArgumentCaptor<List<com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot>> gravados =
                ArgumentCaptor.forClass(List.class);
        verify(pedidoItemFiscalSnapshotRepository).saveAll(gravados.capture());
        assertThat(gravados.getValue().get(0).getVersao()).isEqualTo(3);
    }

    @Test
    void reenvioNaoRecalculaNoSimplesNacionalPoisPisCofinsNaoVemDoMotor() {
        Pedido pedido = pedidoFaturadoParaReenvio();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemMercadoriaComId()));
        stubEmitenteComCrt("SIMPLES_NACIONAL");

        pedidoService.recalcularSnapshotsSemPisCofins(pedido.getId(), TENANT_ID, USER_ID);

        verifyNoInteractions(fiscalServiceClient, pedidoItemFiscalSnapshotRepository, eventPublisher);
    }

    @Test
    void reenvioNaoGravaNadaQuandoOMotorTambemNaoCalculaPisCofins() {
        Pedido pedido = pedidoFaturadoParaReenvio();
        PedidoItem item = itemMercadoriaComId();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(item));
        stubEmitenteComCrt("REGIME_NORMAL");
        when(pedidoItemFiscalSnapshotRepository.findAllByPedidoItemIn(any()))
                .thenReturn(List.of(snapshotDoItem(item, 1, null)));
        when(fiscalServiceClient.calcularItem(any(), any(), any(), eq(TENANT_ID), any(), any(), any(), any()))
                .thenReturn(FiscalServiceClient.ResultadoFiscalItem.builder().build());

        pedidoService.recalcularSnapshotsSemPisCofins(pedido.getId(), TENANT_ID, USER_ID);

        verify(pedidoItemFiscalSnapshotRepository, times(0)).saveAll(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void reenvioNaoRecalculaSnapshotQueJaTemPisCofins() {
        Pedido pedido = pedidoFaturadoParaReenvio();
        PedidoItem item = itemMercadoriaComId();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(item));
        stubEmitenteComCrt("REGIME_NORMAL");
        when(pedidoItemFiscalSnapshotRepository.findAllByPedidoItemIn(any()))
                .thenReturn(List.of(snapshotDoItem(item, 1, "01")));

        pedidoService.recalcularSnapshotsSemPisCofins(pedido.getId(), TENANT_ID, USER_ID);

        verifyNoInteractions(fiscalServiceClient, eventPublisher);
        verify(pedidoItemFiscalSnapshotRepository, times(0)).saveAll(any());
    }

    @Test
    void registrarReenvioNotaPublicaEventoDeAuditoria() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID()).status(StatusPedido.FATURADO).build());

        pedidoService.registrarReenvioNota(pedido);

        ArgumentCaptor<Object> evento = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(evento.capture());
        PedidoAuditoriaEvent auditoria = (PedidoAuditoriaEvent) evento.getValue();
        assertThat(auditoria.acao()).isEqualTo(com.l.erp.common.util.Constants.AUDIT_ACAO_PEDIDO_NOTA_REENVIADA);
        assertThat(auditoria.pedido()).isSameAs(pedido);
    }

    @Test
    void deveFaturarPelaFilialEscolhidaUsandoUfECrtDela() {
        UUID filialId = UUID.randomUUID();
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(new BigDecimal("100.00")).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem itemServico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(new BigDecimal("100.00"))
                .build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemServico));
        when(cadastroServiceClient.buscarEstabelecimentoEmitente(TENANT_ID, USER_ID, filialId, null))
                .thenReturn(new CadastroServiceClient.EstabelecimentoProprioRef(UUID.randomUUID(), "REGIME_NORMAL", "SP"));
        when(fiscalServiceClient.calcularItem(any(), any(), any(), eq(TENANT_ID), any(), any(), any(), any()))
                .thenReturn(FiscalServiceClient.ResultadoFiscalItem.builder().build());
        when(cadastroServiceClient.buscarParcelas(pedido.getCondicaoPagamentoId(), TENANT_ID, USER_ID))
                .thenReturn(List.of(new PedidoService.ParcelaDefinicao(1, 0, new BigDecimal("100"), "BOLETO")));

        PedidoService.FaturamentoResultado resultado = pedidoService.faturar(pedido.getId(), TENANT_ID, USER_ID, filialId);

        assertThat(resultado.pedido().getEstabelecimentoId()).isEqualTo(filialId);
        verify(fiscalServiceClient).calcularItem(any(), any(), any(), eq(TENANT_ID), any(), eq("SP"), eq("REGIME_NORMAL"), any());
    }

    @Test
    void deveFaturarDiretoQuandoPedidoSoServicoEstaConfirmado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(new BigDecimal("100.00")).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem itemServico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(new BigDecimal("100.00"))
                .build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemServico));
        when(fiscalServiceClient.calcularItem(any(), any(), any(), eq(TENANT_ID), any(), any(), any(), any()))
                .thenReturn(FiscalServiceClient.ResultadoFiscalItem.builder().build());
        List<PedidoService.ParcelaDefinicao> parcelas = List.of(
                new PedidoService.ParcelaDefinicao(1, 0, new BigDecimal("100"), "BOLETO"));
        when(cadastroServiceClient.buscarParcelas(pedido.getCondicaoPagamentoId(), TENANT_ID, USER_ID))
                .thenReturn(parcelas);

        PedidoService.FaturamentoResultado resultado = pedidoService.faturar(pedido.getId(), TENANT_ID, USER_ID);

        assertThat(resultado.pedido().getStatus()).isEqualTo(StatusPedido.FATURADO);
    }

    @Test
    void deveLancarNaExpedicaoDePedidoSoServico() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem itemServico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(BigDecimal.TEN).build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemServico));

        assertThatThrownBy(() -> pedidoService.expedir(pedido.getId(), TENANT_ID, USER_ID, UUID.randomUUID(), null,
                null, ModalidadeFrete.SEM_FRETE))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(estoqueService);
    }

    @Test
    void deveLancarAoFaturarPedidoMistoDeConfirmado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).condicaoPagamentoId(UUID.randomUUID())
                .valorTotal(new BigDecimal("100.00")).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        PedidoItem itemMercadoria = item(BigDecimal.ONE, BigDecimal.TEN);
        PedidoItem itemServico = PedidoItem.builder().produtoId(UUID.randomUUID())
                .tipoItem(TipoItemPedido.SERVICO).quantidade(BigDecimal.ONE).precoUnitario(BigDecimal.TEN).build();
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId()))
                .thenReturn(List.of(itemMercadoria, itemServico));

        assertThatThrownBy(() -> pedidoService.faturar(pedido.getId(), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveLancarAoCriarOrcamentoComProdutoInativo() {
        PedidoItem item = PedidoItem.builder().produtoId(UUID.randomUUID())
                .quantidade(BigDecimal.ONE).precoUnitario(BigDecimal.TEN).build();
        stubReferencias(item.getProdutoId(), true, false);

        assertThatThrownBy(() -> pedidoService.criarOrcamento(
                Pedido.builder().clienteId(CLIENTE_ID).build(), List.of(item), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Produto inativo: Produto Teste");
    }

    // ---------------------------------------------------------------- atualizar / recalcularPrecos (Fase 4, §5/§10)

    @Test
    void deveLancarAoAtualizarPedidoQueNaoEstaEmOrcamento() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).clienteId(CLIENTE_ID).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        Pedido dados = Pedido.builder().clienteId(CLIENTE_ID).build();
        List<PedidoItem> itens = List.of(item(BigDecimal.ONE, BigDecimal.TEN));

        assertThatThrownBy(() -> pedidoService.atualizar(pedido.getId(), TENANT_ID, USER_ID, dados, itens))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveLancarAoAtualizarSemItens() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.ORCAMENTO).clienteId(CLIENTE_ID).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        Pedido dados = Pedido.builder().clienteId(CLIENTE_ID).build();

        assertThatThrownBy(() -> pedidoService.atualizar(pedido.getId(), TENANT_ID, USER_ID, dados, List.of()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void deveAtualizarOrcamentoSubstituindoItensERecalculandoTotais() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.ORCAMENTO).clienteId(CLIENTE_ID).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        Pedido dados = Pedido.builder().clienteId(CLIENTE_ID).build();
        PedidoItem novoItem = item(new BigDecimal("3"), new BigDecimal("15.00"));
        stubTipoMercadoria(novoItem.getProdutoId());

        Pedido resultado = pedidoService.atualizar(pedido.getId(), TENANT_ID, USER_ID, dados, List.of(novoItem));

        assertThat(resultado.getValorTotal()).isEqualByComparingTo("45.00");
        assertThat(resultado.getDataEmissao()).isEqualTo(LocalDate.now());
    }

    @Test
    void deveAtualizarPedidoSemFixarPrecoManualQuandoFrontReenviaPrecoInalterado() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.ORCAMENTO).clienteId(CLIENTE_ID).build());
        UUID produtoId = UUID.randomUUID();
        PedidoItem itemExistente = PedidoItem.builder().produtoId(produtoId)
                .tipoItem(TipoItemPedido.MERCADORIA).quantidade(new BigDecimal("2"))
                .precoUnitario(new BigDecimal("10.00")).precoManual(false).build();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemExistente));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));
        UUID novaTabelaId = UUID.randomUUID();
        when(cadastroServiceClient.resolverPreco(produtoId, CLIENTE_ID, TENANT_ID, USER_ID))
                .thenReturn(new CadastroServiceClient.PrecoResolvidoRef(novaTabelaId, "PADRAO", new BigDecimal("9.00")));
        stubTipoMercadoria(produtoId);

        Pedido dados = Pedido.builder().clienteId(CLIENTE_ID).build();
        PedidoItem itemReenviado = PedidoItem.builder().produtoId(produtoId)
                .tipoItem(TipoItemPedido.MERCADORIA).quantidade(new BigDecimal("2"))
                .precoUnitario(new BigDecimal("10.00")).build();

        pedidoService.atualizar(pedido.getId(), TENANT_ID, USER_ID, dados, List.of(itemReenviado));

        assertThat(itemReenviado.getPrecoManual()).isFalse();
        assertThat(itemReenviado.getPrecoUnitario()).isEqualByComparingTo("9.00");
        assertThat(itemReenviado.getTabelaPrecoId()).isEqualTo(novaTabelaId);
    }

    @Test
    void deveLancarAoRecalcularPrecosDePedidoQueNaoEstaEmOrcamento() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .status(StatusPedido.CONFIRMADO).build());
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> pedidoService.recalcularPrecos(pedido.getId(), TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void recalcularPrecosDeveIgnorarItemComPrecoManual() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .clienteId(CLIENTE_ID).status(StatusPedido.ORCAMENTO).build());
        PedidoItem itemManual = item(new BigDecimal("2"), new BigDecimal("10.00"));
        itemManual.setPrecoManual(true);
        itemManual.setDesconto(BigDecimal.ZERO);
        itemManual.setValorTotal(new BigDecimal("20.00"));
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemManual));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        Pedido resultado = pedidoService.recalcularPrecos(pedido.getId(), TENANT_ID, USER_ID);

        verifyNoInteractions(cadastroServiceClient);
        assertThat(itemManual.getPrecoUnitario()).isEqualByComparingTo("10.00");
        assertThat(resultado.getValorTotal()).isEqualByComparingTo("20.00");
    }

    @Test
    void recalcularPrecosDeveReresolverItemSemOverrideManual() {
        Pedido pedido = pedidoComTenant(Pedido.builder().id(UUID.randomUUID())
                .clienteId(CLIENTE_ID).status(StatusPedido.ORCAMENTO).build());
        PedidoItem itemAuto = item(new BigDecimal("2"), new BigDecimal("10.00"));
        itemAuto.setPrecoManual(false);
        itemAuto.setDesconto(BigDecimal.ZERO);
        UUID novaTabelaId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(pedido.getId(), TENANT_ID)).thenReturn(Optional.of(pedido));
        when(pedidoItemRepository.findAllByPedidoId(pedido.getId())).thenReturn(List.of(itemAuto));
        when(cadastroServiceClient.resolverPreco(itemAuto.getProdutoId(), CLIENTE_ID, TENANT_ID, USER_ID))
                .thenReturn(new CadastroServiceClient.PrecoResolvidoRef(novaTabelaId, "PADRAO", new BigDecimal("12.00")));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));

        Pedido resultado = pedidoService.recalcularPrecos(pedido.getId(), TENANT_ID, USER_ID);

        assertThat(itemAuto.getPrecoUnitario()).isEqualByComparingTo("12.00");
        assertThat(itemAuto.getTabelaPrecoId()).isEqualTo(novaTabelaId);
        assertThat(itemAuto.getOrigemPreco()).isEqualTo("PADRAO");
        assertThat(resultado.getValorTotal()).isEqualByComparingTo("24.00");
    }
}
